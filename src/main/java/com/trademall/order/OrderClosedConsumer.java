package com.trademall.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.Constants;
import com.trademall.coupon.mapper.UserCouponMapper;
import com.trademall.outbox.OutboxConsumer;
import com.trademall.outbox.entity.OutboxMessage;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * ORDER_CLOSED 消费者（库存域/营销域）：
 * 订单关闭 -> 回补库存 + 释放优惠券。
 * 消费幂等：库存回补/券释放均为条件更新，影响行数=0 视为已处理。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderClosedConsumer implements OutboxConsumer {

    private final StockService stockService;
    private final UserCouponMapper userCouponMapper;
    private final ObjectMapper objectMapper;

    @Override
    public String topic() {
        return Constants.OutboxTopic.ORDER_CLOSED;
    }

    @Override
    @SneakyThrows
    @Transactional
    public void consume(OutboxMessage message) {
        JsonNode payload = objectMapper.readTree(message.getPayload());
        String orderNo = payload.get("orderNo").asText();
        // 回补库存（幂等：条件更新）
        JsonNode items = payload.get("items");
        if (items != null && items.isArray()) {
            for (JsonNode item : items) {
                Long productId = item.get("productId").asLong();
                int quantity = item.get("quantity").asInt();
                stockService.releaseDeduct(productId, quantity, orderNo, "订单关闭回补");
            }
        }
        // 释放优惠券（幂等：条件更新）
        JsonNode couponId = payload.get("userCouponId");
        if (couponId != null && !couponId.isNull()) {
            userCouponMapper.releaseCoupon(couponId.asLong(), orderNo);
        }
        log.info("订单关闭补偿完成 orderNo={}", orderNo);
    }
}
