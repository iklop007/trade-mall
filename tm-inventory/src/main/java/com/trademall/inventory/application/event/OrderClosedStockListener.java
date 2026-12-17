package com.trademall.inventory.application.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.mq.MqEnvelope;
import com.trademall.common.mq.TraceContext;
import com.trademall.inventory.application.StockReleaseAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * ORDER_CLOSED 消费：关单释放预扣库存（台账 RESERVED→RELEASED + locked→available）。
 * 幂等由台账条件迁移保证；技术异常抛出走 RocketMQ 重试，超限进 %DLQ%。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(topic = "ORDER_CLOSED", consumerGroup = "tm-inventory-order-closed",
        maxReconsumeTimes = 5, consumeThreadNumber = 10)
public class OrderClosedStockListener implements RocketMQListener<MessageExt> {

    private final StockReleaseAppService stockReleaseAppService;
    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(MessageExt msg) {
        TraceContext.restore(msg.getUserProperty("traceId"));
        try {
            MqEnvelope envelope = objectMapper.readValue(msg.getBody(), MqEnvelope.class);
            JsonNode payload = objectMapper.valueToTree(envelope.getPayload());
            String orderNo = payload.get("orderNo").asText();
            String reason = payload.hasNonNull("reason") ? payload.get("reason").asText() : "订单关闭释放";
            stockReleaseAppService.releaseByOrder(orderNo, reason);
        } catch (Exception e) {
            // 技术异常：抛出走 RocketMQ 重试（业务幂等由台账状态机保证）
            log.error("ORDER_CLOSED 消费失败 bizKey={}", msg.getKeys(), e);
            throw new RuntimeException("ORDER_CLOSED 消费失败", e);
        } finally {
            TraceContext.clear();
        }
    }
}
