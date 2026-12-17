package com.trademall.trade.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.api.payment.dto.PaymentDTO;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.common.resilience.CircuitBreaker;
import com.trademall.trade.application.local.OrderStateLocalService;
import com.trademall.trade.application.tx.DuplicateOrderSignal;
import com.trademall.trade.application.tx.OrderCreateTxService;
import com.trademall.trade.application.tx.OrderCreateTxService.OrderCreateCmd;
import com.trademall.trade.application.tx.OrderCreateTxService.PurchaseLine;
import com.trademall.trade.domain.fulfillment.Fulfillment;
import com.trademall.trade.domain.order.Order;
import com.trademall.trade.domain.order.OrderEvent;
import com.trademall.trade.domain.order.OrderItem;
import com.trademall.trade.domain.order.OrderStatus;
import com.trademall.trade.domain.refund.Refund;
import com.trademall.trade.domain.shared.IdempotencyRecord;
import com.trademall.trade.infrastructure.persistence.mapper.FulfillmentMapper;
import com.trademall.trade.infrastructure.persistence.mapper.IdempotencyMapper;
import com.trademall.trade.infrastructure.persistence.mapper.OrderEventMapper;
import com.trademall.trade.infrastructure.persistence.mapper.OrderItemMapper;
import com.trademall.trade.infrastructure.persistence.mapper.RefundMapper;
import com.trademall.trade.infrastructure.rpc.CatalogFacade;
import com.trademall.trade.infrastructure.rpc.MarketingFacade;
import com.trademall.trade.infrastructure.rpc.PaymentFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 订单应用服务（编排层，无事务注解）：
 * token 防重 → 跨域组装购买项（Dubbo）→ G1 全局事务 → 事务外清购物车。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderAppService {

    private static final String IDEMPOTENCY_TYPE_CREATE_ORDER = Constants.IdempotencyBizType.CREATE_ORDER;

    private final OrderStateLocalService orderStateLocalService;
    private final OrderCreateTxService orderCreateTxService;
    private final IdempotencyMapper idempotencyMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderEventMapper orderEventMapper;
    private final FulfillmentMapper fulfillmentMapper;
    private final RefundMapper refundMapper;
    private final CatalogFacade catalogFacade;
    private final MarketingFacade marketingFacade;
    private final PaymentFacade paymentFacade;
    private final StringRedisTemplate redisTemplate;

    @Value("${trade.order.close-minutes}")
    private long closeMinutes;

    /** 营销域熔断器：营销故障不影响下单核心链路 */
    private final CircuitBreaker couponBreaker = new CircuitBreaker("coupon-service");

    /** 下单请求（与旧单体字段一致，前端零改动） */
    public record OrderCreateRequest(String token, List<Long> cartItemIds, Long productId,
                                     Integer quantity, Long userCouponId, String receiverName,
                                     String receiverPhone, String receiverAddress, String remark) {
    }

    /** 订单展示 VO（payment 经 Dubbo 聚合，失败降级 null） */
    public static class OrderVO {
        public Order order;
        public List<OrderItem> items;
        public List<OrderEvent> events;
        public PaymentDTO payment;
        public Fulfillment fulfillment;
        public Refund refund;
    }

    /** 申请防重 token（前端进入结算页时获取） */
    public String createToken(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set("order:token:" + userId + ":" + token, "1", Duration.ofMinutes(5));
        return token;
    }

    /**
     * 创建订单（编排层）：防重 token → 组装购买项 → G1 全局事务 → 清购物车（事务外）。
     */
    public String createOrder(Long userId, OrderCreateRequest req) {
        if (req.token() == null || req.token().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "缺少防重 token，请返回结算页重新提交");
        }
        // 1. Redis 防重 token：一次性删除，删不到说明已提交过
        String tokenKey = "order:token:" + userId + ":" + req.token();
        if (!Boolean.TRUE.equals(redisTemplate.delete(tokenKey))) {
            throw new BizException(ResultCode.DUPLICATE_SUBMIT, "请勿重复提交订单");
        }
        // 2. 组装购买项（价格以商品中心为准，防篡改）
        List<PurchaseLine> lines = buildPurchaseLines(userId, req);
        BigDecimal total = lines.stream()
                .map(i -> i.price().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // 3. 优惠券只读评估：熔断保护 + 业务校验（业务失败上抛，技术故障降级无优惠）
        Long userCouponId = null;
        BigDecimal discount = BigDecimal.ZERO;
        if (req.userCouponId() != null) {
            try {
                var result = couponBreaker.run(
                        () -> marketingFacade.couponQuery().evaluate(req.userCouponId(), userId, total),
                        () -> {
                            log.warn("营销服务熔断降级：改为无优惠下单 userId={}", userId);
                            return com.trademall.api.marketing.dto.CouponEvaluateDTO.none();
                        });
                userCouponId = result.getUserCouponId();
                discount = result.getDiscountAmount() == null ? BigDecimal.ZERO : result.getDiscountAmount();
            } catch (BizException e) {
                throw e;
            }
        }
        // 4. G1 全局事务
        String orderNo = IdWorker.getIdStr();
        OrderCreateCmd cmd = new OrderCreateCmd(orderNo, userId, 1, userCouponId, total, discount,
                total.subtract(discount), lines,
                req.receiverName(), req.receiverPhone(), req.receiverAddress(), req.remark(),
                IDEMPOTENCY_TYPE_CREATE_ORDER, userId + ":" + req.token());
        try {
            orderCreateTxService.createGlobal(cmd);
        } catch (DuplicateOrderSignal e) {
            // 幂等命中：全局事务已回滚（库存/券 cancel 自动执行），返回首次订单
            IdempotencyRecord existing = idempotencyMapper.selectOne(new QueryWrapper<IdempotencyRecord>()
                    .eq("biz_type", IDEMPOTENCY_TYPE_CREATE_ORDER)
                    .eq("biz_key", userId + ":" + req.token()));
            String firstOrderNo = existing == null ? orderNo : existing.getOrderNo();
            log.info("幂等命中，返回首次订单 orderNo={}", firstOrderNo);
            return firstOrderNo;
        }
        // 5. 清购物车（事务外 best-effort，失败仅告警）
        catalogFacade.removeCartItems(userId, req.cartItemIds());
        log.info("订单创建成功 orderNo={} userId={} payAmount={}", orderNo, userId, cmd.payAmount());
        return orderNo;
    }

    /** 组装购买项：购物车结算或直接购买，商品校验与价格以商品中心为准 */
    private List<PurchaseLine> buildPurchaseLines(Long userId, OrderCreateRequest req) {
        List<PurchaseLine> items = new ArrayList<>();
        if (req.cartItemIds() != null && !req.cartItemIds().isEmpty()) {
            // 归属校验下沉到购物车中心
            var cartItems = catalogFacade.listForCheckout(userId, req.cartItemIds());
            var skuMap = catalogFacade.listSkus(cartItems.stream()
                    .map(com.trademall.api.cart.dto.CartItemDTO::getProductId).distinct().toList());
            for (var ci : cartItems) {
                var sku = skuMap.get(ci.getProductId());
                if (sku == null) {
                    throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
                }
                items.add(new PurchaseLine(sku.getId(), ci.getQuantity(), sku.getPrice(),
                        sku.getTitle(), sku.getMainImage()));
            }
        } else if (req.productId() != null) {
            int qty = req.quantity() == null ? 1 : req.quantity();
            var sku = catalogFacade.getOnSaleSku(req.productId());
            items.add(new PurchaseLine(sku.getId(), qty, sku.getPrice(), sku.getTitle(), sku.getMainImage()));
        }
        if (items.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "没有可结算的商品");
        }
        return items;
    }

    /** 用户取消订单（仅待支付） */
    public void cancelOrder(Long userId, String orderNo) {
        Order order = checkOwnOrder(userId, orderNo);
        orderStateLocalService.closeOrder(order, "用户主动取消");
    }

    /** 超时未支付订单自动关闭（定时任务调用） */
    public int closeTimeoutOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(closeMinutes);
        List<Order> timeoutOrders = orderStateLocalService.listTimeoutWaitPay(deadline, 50);
        int count = 0;
        for (Order order : timeoutOrders) {
            try {
                orderStateLocalService.closeOrder(order, "超时未支付自动关闭");
                count++;
            } catch (Exception e) {
                log.warn("超时关单失败（可能并发处理） orderNo={}", order.getOrderNo());
            }
        }
        if (count > 0) {
            log.info("超时关单任务处理 {} 单", count);
        }
        return count;
    }

    /** 订单分页 */
    public Page<OrderVO> pageOrders(Long userId, Integer status, int page, int size) {
        Page<Order> orderPage = orderStateLocalService.pageByUser(userId, status, page, size);
        Page<OrderVO> voPage = new Page<>(page, size, orderPage.getTotal());
        voPage.setRecords(orderPage.getRecords().stream()
                .map(o -> buildVO(o, false))
                .toList());
        return voPage;
    }

    /** 订单详情（含状态流水、支付、履约、售后信息） */
    public OrderVO getDetail(Long userId, String orderNo) {
        Order order = checkOwnOrder(userId, orderNo);
        return buildVO(order, true);
    }

    private Order checkOwnOrder(Long userId, String orderNo) {
        Order order = orderStateLocalService.getByOrderNo(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "订单不存在");
        }
        return order;
    }

    private OrderVO buildVO(Order order, boolean withEvents) {
        OrderVO vo = new OrderVO();
        vo.order = order;
        vo.items = orderItemMapper.selectList(new QueryWrapper<OrderItem>().eq("order_no", order.getOrderNo()));
        vo.payment = paymentFacade.getByOrderNo(order.getOrderNo());
        vo.fulfillment = fulfillmentMapper.selectOne(
                new QueryWrapper<Fulfillment>().eq("order_no", order.getOrderNo()));
        vo.refund = refundMapper.selectOne(new QueryWrapper<Refund>()
                .eq("order_no", order.getOrderNo()).orderByDesc("id").last("LIMIT 1"));
        if (withEvents) {
            vo.events = orderEventMapper.selectList(new QueryWrapper<OrderEvent>()
                    .eq("order_no", order.getOrderNo()).orderByAsc("id"));
        }
        return vo;
    }
}
