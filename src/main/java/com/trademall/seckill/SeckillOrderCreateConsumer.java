package com.trademall.seckill;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.Constants;
import com.trademall.order.OrderService;
import com.trademall.order.OrderStateMachine;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.order.entity.OrderItem;
import com.trademall.order.mapper.OrderItemMapper;
import com.trademall.order.mapper.OrderMapper;
import com.trademall.outbox.OutboxConsumer;
import com.trademall.outbox.entity.OutboxMessage;
import com.trademall.product.entity.Product;
import com.trademall.product.mapper.ProductMapper;
import com.trademall.seckill.entity.SeckillOrder;
import com.trademall.seckill.mapper.SeckillActivityMapper;
import com.trademall.seckill.mapper.SeckillOrderMapper;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * SECKILL_ORDER_CREATE 消费者：异步创建秒杀订单。
 *
 * 超卖兜底：DB 条件更新（stock_sold < stock_total）失败即拦截，
 * 并补偿 Redis 库存 —— Redis 快路径 + DB 最终防线的闭环。
 * 消费幂等：seckill_order.order_no 已填则跳过（消息重复投递）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillOrderCreateConsumer implements OutboxConsumer {

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillActivityMapper activityMapper;
    private final ProductMapper productMapper;
    private final StockService stockService;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStateMachine stateMachine;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public String topic() {
        return Constants.OutboxTopic.SECKILL_ORDER_CREATE;
    }

    @Override
    @SneakyThrows
    @Transactional
    public void consume(OutboxMessage message) {
        JsonNode payload = objectMapper.readTree(message.getPayload());
        Long activityId = payload.get("activityId").asLong();
        Long userId = payload.get("userId").asLong();
        Long productId = payload.get("productId").asLong();
        BigDecimal seckillPrice = new BigDecimal(payload.get("seckillPrice").asText());

        SeckillOrder so = seckillOrderMapper.selectOne(new QueryWrapper<SeckillOrder>()
                .eq("activity_id", activityId).eq("user_id", userId));
        if (so == null) {
            log.warn("秒杀防重记录不存在，跳过 activityId={} userId={}", activityId, userId);
            return;
        }
        // 幂等：订单已生成
        if (so.getOrderNo() != null && !so.getOrderNo().isEmpty()) {
            return;
        }
        // DB 兜底防线：条件更新失败 = 超卖，补偿 Redis 后拦截
        int sold = activityMapper.incrSold(activityId);
        if (sold == 0) {
            redisTemplate.opsForValue().increment("seckill:stock:" + activityId);
            log.warn("【超卖拦截】DB 兜底拦截成功 activityId={} userId={}", activityId, userId);
            return;
        }
        String orderNo = IdWorker.getIdStr();
        try {
            Product product = productMapper.selectById(productId);
            // 商品库存预扣（Redis + DB）
            stockService.preDeduct(productId, 1, orderNo, "秒杀下单预扣");
            // 创建订单（秒杀价）
            Order order = new Order();
            order.setOrderNo(orderNo);
            order.setUserId(userId);
            order.setTotalAmount(seckillPrice);
            order.setDiscountAmount(BigDecimal.ZERO);
            order.setPayAmount(seckillPrice);
            order.setStatus(OrderStatus.WAIT_PAY);
            order.setSource(2);
            order.setReceiverName("");
            order.setReceiverPhone("");
            order.setReceiverAddress("");
            order.setRemark("秒杀订单");
            order.setVersion(0);
            orderMapper.insert(order);
            OrderItem item = new OrderItem();
            item.setOrderNo(orderNo);
            item.setProductId(productId);
            item.setProductTitle(product == null ? "" : product.getTitle());
            item.setProductImage(product == null ? "" : product.getMainImage());
            item.setPrice(seckillPrice);
            item.setQuantity(1);
            item.setTotalAmount(seckillPrice);
            orderItemMapper.insert(item);
            stateMachine.recordEvent(orderNo, 0, OrderStatus.WAIT_PAY,
                    OrderStateMachine.EVENT_CREATE, "秒杀订单创建");
            so.setOrderNo(orderNo);
            seckillOrderMapper.updateById(so);
            log.info("秒杀订单创建成功 orderNo={} activityId={} userId={}", orderNo, activityId, userId);
        } catch (Exception e) {
            // 订单创建失败：补偿 Redis 活动库存 + 商品预扣，消息重试时重建
            redisTemplate.opsForValue().increment("seckill:stock:" + activityId);
            try {
                stockService.releaseDeduct(productId, 1, orderNo, "秒杀订单创建失败补偿");
            } catch (Exception ignored) {
            }
            throw e;
        }
    }
}
