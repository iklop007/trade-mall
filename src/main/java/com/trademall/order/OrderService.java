package com.trademall.order;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.cart.entity.CartItem;
import com.trademall.cart.mapper.CartItemMapper;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.common.entity.IdempotencyRecord;
import com.trademall.common.mapper.IdempotencyRecordMapper;
import com.trademall.coupon.CouponClient;
import com.trademall.fulfillment.entity.Fulfillment;
import com.trademall.fulfillment.mapper.FulfillmentMapper;
import com.trademall.limiter.CircuitBreaker;
import com.trademall.order.entity.Order;
import com.trademall.order.entity.OrderEvent;
import com.trademall.order.entity.OrderItem;
import com.trademall.order.mapper.OrderEventMapper;
import com.trademall.order.mapper.OrderItemMapper;
import com.trademall.order.mapper.OrderMapper;
import com.trademall.outbox.OutboxPublisher;
import com.trademall.payment.entity.Payment;
import com.trademall.payment.mapper.PaymentMapper;
import com.trademall.product.entity.Product;
import com.trademall.product.mapper.ProductMapper;
import com.trademall.refund.entity.Refund;
import com.trademall.refund.mapper.RefundMapper;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 订单服务 —— 交易域核心。
 *
 * 下单流程（防重三件套 + 库存预扣 + 券锁定 + 本地消息表）：
 *   1. Redis 防重 token（SETNX 语义，5 分钟有效）
 *   2. DB 幂等表唯一索引兜底（biz_type + biz_key），重复提交返回首次结果
 *   3. 商品校验（价格以 DB 为准，防前端篡改）
 *   4. 库存预扣（Redis Lua + DB 条件更新，见 StockService）
 *   5. 优惠券锁定（熔断保护，营销故障时降级为无优惠下单）
 *   6. 订单 + 明细 + 状态流水 同事务落库，幂等记录同事务写入
 *   7. 任一环节失败 → 补偿已预扣库存，保证不产生"库存扣了但订单没建成"
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final String IDEMPOTENCY_TYPE_CREATE_ORDER = "CREATE_ORDER";

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderEventMapper orderEventMapper;
    private final OrderStateMachine stateMachine;
    private final IdempotencyRecordMapper idempotencyMapper;
    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final StockService stockService;
    private final CouponClient couponClient;
    private final OutboxPublisher outboxPublisher;
    private final StringRedisTemplate redisTemplate;
    private final PlatformTransactionManager transactionManager;
    private final PaymentMapper paymentMapper;
    private final FulfillmentMapper fulfillmentMapper;
    private final RefundMapper refundMapper;

    @Value("${trade.order.close-minutes}")
    private long closeMinutes;

    /** 营销域熔断器：营销故障不影响下单核心链路 */
    private final CircuitBreaker couponBreaker = new CircuitBreaker("coupon-service");

    /** 下单请求 */
    public record OrderCreateRequest(String token, List<Long> cartItemIds, Long productId,
                                     Integer quantity, Long userCouponId, String receiverName,
                                     String receiverPhone, String receiverAddress, String remark) {
    }

    /** 购买项 */
    public record PurchaseItem(Long productId, Integer quantity, BigDecimal price,
                               String title, String image) {
    }

    /** 事务内执行结果 */
    private record CreateTxResult(String orderNo, boolean duplicated) {
    }

    /** 订单展示 VO */
    public static class OrderVO {
        public Order order;
        public List<OrderItem> items;
        public List<OrderEvent> events;
        public Payment payment;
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
     * 创建订单（编排层，无整体事务 —— 事务边界在 txTemplate 内）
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
        // 2. 组装购买项（价格以 DB 为准，防篡改）
        List<PurchaseItem> items = buildPurchaseItems(userId, req);
        // 3. 库存预扣（事务外执行，失败需补偿）
        String orderNo = IdWorker.getIdStr();
        List<PurchaseItem> deducted = new ArrayList<>();
        try {
            for (PurchaseItem item : items) {
                stockService.preDeduct(item.productId(), item.quantity(), orderNo, "下单预扣");
                deducted.add(item);
            }
        } catch (BizException e) {
            compensateDeducted(deducted, orderNo, "部分预扣失败补偿");
            throw e;
        }
        // 4. DB 事务：幂等记录 + 券锁定 + 订单落库 + 清购物车
        CreateTxResult txResult;
        try {
            txResult = new TransactionTemplate(transactionManager).execute(status -> doCreateInTx(userId, req, items, orderNo));
        } catch (Exception e) {
            compensateDeducted(deducted, orderNo, "下单失败补偿");
            throw e;
        }
        if (txResult == null) {
            compensateDeducted(deducted, orderNo, "下单失败补偿");
            throw new BizException(ResultCode.BIZ_ERROR, "下单失败");
        }
        if (txResult.duplicated()) {
            // 幂等命中：返回首次下单结果，补偿本次预扣
            compensateDeducted(deducted, orderNo, "幂等命中补偿");
            log.info("幂等命中，返回首次订单 orderNo={} token={}", txResult.orderNo(), req.token());
            return txResult.orderNo();
        }
        log.info("订单创建成功 orderNo={} userId={} payAmount={}", orderNo, userId, req);
        return orderNo;
    }

    /**
     * 事务内下单（幂等表写入与业务数据同事务提交）
     */
    private CreateTxResult doCreateInTx(Long userId, OrderCreateRequest req,
                                        List<PurchaseItem> items, String orderNo) {
        // 幂等表：唯一索引 (biz_type, biz_key) 兜底，重复请求返回首次结果
        try {
            IdempotencyRecord rec = new IdempotencyRecord();
            rec.setBizType(IDEMPOTENCY_TYPE_CREATE_ORDER);
            rec.setBizKey(userId + ":" + req.token());
            rec.setOrderNo(orderNo);
            rec.setResult("");
            idempotencyMapper.insert(rec);
        } catch (DuplicateKeyException e) {
            IdempotencyRecord existing = idempotencyMapper.selectOne(new QueryWrapper<IdempotencyRecord>()
                    .eq("biz_type", IDEMPOTENCY_TYPE_CREATE_ORDER)
                    .eq("biz_key", userId + ":" + req.token()));
            return new CreateTxResult(existing == null ? orderNo : existing.getOrderNo(), true);
        }
        // 金额计算
        BigDecimal total = items.stream()
                .map(i -> i.price().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // 优惠券：熔断保护 + 业务校验（业务失败上抛回滚，技术故障降级无优惠）
        CouponClient.LockResult couponResult = CouponClient.LockResult.none();
        if (req.userCouponId() != null) {
            try {
                couponResult = couponBreaker.run(
                        () -> couponClient.lock(req.userCouponId(), userId, orderNo, total),
                        () -> {
                            log.warn("营销服务熔断降级：订单 {} 改为无优惠下单", orderNo);
                            return CouponClient.LockResult.none();
                        });
            } catch (BizException e) {
                throw e;
            }
        }
        BigDecimal discount = couponResult == null ? BigDecimal.ZERO : couponResult.discountAmount();
        Long userCouponId = couponResult == null ? null : couponResult.userCouponId();
        // 订单落库
        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setTotalAmount(total);
        order.setDiscountAmount(discount);
        order.setPayAmount(total.subtract(discount));
        order.setStatus(OrderStatus.WAIT_PAY);
        order.setSource(1);
        order.setUserCouponId(userCouponId);
        order.setReceiverName(req.receiverName() == null ? "" : req.receiverName());
        order.setReceiverPhone(req.receiverPhone() == null ? "" : req.receiverPhone());
        order.setReceiverAddress(req.receiverAddress() == null ? "" : req.receiverAddress());
        order.setRemark(req.remark() == null ? "" : req.remark());
        order.setVersion(0);
        orderMapper.insert(order);
        // 订单明细（商品快照）
        for (PurchaseItem item : items) {
            OrderItem oi = new OrderItem();
            oi.setOrderNo(orderNo);
            oi.setProductId(item.productId());
            oi.setProductTitle(item.title());
            oi.setProductImage(item.image());
            oi.setPrice(item.price());
            oi.setQuantity(item.quantity());
            oi.setTotalAmount(item.price().multiply(BigDecimal.valueOf(item.quantity())));
            orderItemMapper.insert(oi);
        }
        // 状态流水
        stateMachine.recordEvent(orderNo, 0, OrderStatus.WAIT_PAY,
                OrderStateMachine.EVENT_CREATE, "订单创建");
        // 清理购物车
        if (req.cartItemIds() != null && !req.cartItemIds().isEmpty()) {
            cartItemMapper.deleteBatchIds(req.cartItemIds());
        }
        return new CreateTxResult(orderNo, false);
    }

    /** 组装购买项 */
    private List<PurchaseItem> buildPurchaseItems(Long userId, OrderCreateRequest req) {
        List<PurchaseItem> items = new ArrayList<>();
        if (req.cartItemIds() != null && !req.cartItemIds().isEmpty()) {
            List<CartItem> cartItems = cartItemMapper.selectBatchIds(req.cartItemIds());
            for (CartItem ci : cartItems) {
                if (!ci.getUserId().equals(userId)) {
                    throw new BizException(ResultCode.BIZ_ERROR, "购物车数据异常");
                }
                Product p = checkProduct(ci.getProductId());
                items.add(new PurchaseItem(p.getId(), ci.getQuantity(), p.getPrice(), p.getTitle(), p.getMainImage()));
            }
        } else if (req.productId() != null) {
            int qty = req.quantity() == null ? 1 : req.quantity();
            Product p = checkProduct(req.productId());
            items.add(new PurchaseItem(p.getId(), qty, p.getPrice(), p.getTitle(), p.getMainImage()));
        }
        if (items.isEmpty()) {
            throw new BizException(ResultCode.PARAM_ERROR, "没有可结算的商品");
        }
        return items;
    }

    private Product checkProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
        }
        return product;
    }

    /** 补偿已预扣库存 */
    private void compensateDeducted(List<PurchaseItem> deducted, String orderNo, String desc) {
        for (PurchaseItem item : deducted) {
            try {
                stockService.releaseDeduct(item.productId(), item.quantity(), orderNo, desc);
            } catch (Exception e) {
                log.error("库存补偿失败，等待库存对账任务兜底 productId={}", item.productId(), e);
            }
        }
    }

    /** 用户取消订单（仅待支付） */
    public void cancelOrder(Long userId, String orderNo) {
        Order order = checkOwnOrder(userId, orderNo);
        closeOrder(order, "用户主动取消");
    }

    /**
     * 关闭订单：条件更新状态 + 状态流水 + 本地消息表（异步回补库存/释放券）
     */
    public void closeOrder(Order order, String reason) {
        int rows = orderMapper.markClosed(order.getOrderNo(), order.getVersion(), reason);
        if (rows == 0) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "订单状态已变化，请刷新后重试");
        }
        stateMachine.recordEvent(order.getOrderNo(), OrderStatus.WAIT_PAY, OrderStatus.CLOSED,
                OrderStateMachine.EVENT_CLOSE, reason);
        publishOrderClosed(order, reason);
    }

    /** 订单支付成功（10->20 条件更新），返回影响行数，0 表示状态已变化 */
    public int markOrderPaid(Order order) {
        return orderMapper.markPaid(order.getOrderNo(), order.getVersion());
    }

    /** 发货（20->30 条件更新） */
    public int markOrderShipped(Order order) {
        return orderMapper.markShipped(order.getOrderNo(), order.getVersion());
    }

    /** 签收（30->40 条件更新） */
    public int markOrderSigned(Order order) {
        return orderMapper.markSigned(order.getOrderNo(), order.getVersion());
    }

    /** 完成（40->50 条件更新） */
    public int markOrderCompleted(Order order) {
        return orderMapper.markCompleted(order.getOrderNo(), order.getVersion());
    }

    /** 进入退款中（20/30/40 -> 70 条件更新） */
    public int markOrderRefunding(Order order) {
        return orderMapper.markRefunding(order.getOrderNo(), order.getStatus(), order.getVersion());
    }

    /** 退款成功（70->80 条件更新） */
    public int markOrderRefunded(Order order) {
        return orderMapper.markRefunded(order.getOrderNo(), order.getVersion());
    }

    /** 售后拒绝回退（70->20 条件更新） */
    public int markOrderPaidFromRefund(Order order) {
        return orderMapper.markPaidFromRefund(order.getOrderNo(), order.getVersion());
    }

    /** 发布"订单关闭"消息：库存回补 + 券释放（异步解耦演示） */
    public void publishOrderClosed(Order order, String reason) {
        List<OrderItem> orderItems = orderItemMapper.selectList(
                new QueryWrapper<OrderItem>().eq("order_no", order.getOrderNo()));
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderNo", order.getOrderNo());
        payload.put("userCouponId", order.getUserCouponId());
        payload.put("reason", reason);
        payload.put("items", orderItems.stream()
                .map(i -> Map.of("productId", i.getProductId(), "quantity", i.getQuantity()))
                .toList());
        outboxPublisher.publish(Constants.OutboxTopic.ORDER_CLOSED, order.getOrderNo(), payload);
    }

    /** 超时未支付订单自动关闭（定时任务调用） */
    public int closeTimeoutOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(closeMinutes);
        List<Order> timeoutOrders = orderMapper.selectList(new QueryWrapper<Order>()
                .eq("status", OrderStatus.WAIT_PAY)
                .le("created_at", deadline)
                .last("LIMIT 50"));
        int count = 0;
        for (Order order : timeoutOrders) {
            try {
                closeOrder(order, "超时未支付自动关闭");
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
        QueryWrapper<Order> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("created_at");
        Page<Order> orderPage = orderMapper.selectPage(new Page<>(page, size), qw);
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

    /** 按订单号查询（内部使用） */
    public Order getByOrderNo(String orderNo) {
        return orderMapper.selectOne(new QueryWrapper<Order>().eq("order_no", orderNo));
    }

    private Order checkOwnOrder(Long userId, String orderNo) {
        Order order = getByOrderNo(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "订单不存在");
        }
        return order;
    }

    private OrderVO buildVO(Order order, boolean withEvents) {
        OrderVO vo = new OrderVO();
        vo.order = order;
        vo.items = orderItemMapper.selectList(new QueryWrapper<OrderItem>().eq("order_no", order.getOrderNo()));
        vo.payment = paymentMapper.selectOne(new QueryWrapper<Payment>().eq("order_no", order.getOrderNo()));
        vo.fulfillment = fulfillmentMapper.selectOne(new QueryWrapper<Fulfillment>().eq("order_no", order.getOrderNo()));
        vo.refund = refundMapper.selectOne(new QueryWrapper<Refund>().eq("order_no", order.getOrderNo()).orderByDesc("id").last("LIMIT 1"));
        if (withEvents) {
            vo.events = orderEventMapper.selectList(new QueryWrapper<OrderEvent>()
                    .eq("order_no", order.getOrderNo()).orderByAsc("id"));
        }
        return vo;
    }
}
