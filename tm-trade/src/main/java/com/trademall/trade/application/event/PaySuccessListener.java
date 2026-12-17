package com.trademall.trade.application.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.mq.MqEnvelope;
import com.trademall.common.mq.TraceContext;
import com.trademall.trade.application.FulfillmentAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * PAY_SUCCESS 消费：支付成功 → 履约发货。
 * 幂等：t_fulfillment(order_no) 唯一键 + 订单 20→30 条件更新双重保证。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(topic = "PAY_SUCCESS", consumerGroup = "tm-trade-pay-success",
        maxReconsumeTimes = 5, consumeThreadNumber = 10)
public class PaySuccessListener implements RocketMQListener<MessageExt> {

    private final FulfillmentAppService fulfillmentAppService;
    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(MessageExt msg) {
        TraceContext.restore(msg.getUserProperty("traceId"));
        try {
            MqEnvelope envelope = objectMapper.readValue(msg.getBody(), MqEnvelope.class);
            JsonNode payload = objectMapper.valueToTree(envelope.getPayload());
            String orderNo = payload.get("orderNo").asText();
            fulfillmentAppService.onPaySuccess(orderNo);
        } catch (Exception e) {
            log.error("PAY_SUCCESS 消费失败 bizKey={}", msg.getKeys(), e);
            throw new RuntimeException("PAY_SUCCESS 消费失败", e);
        } finally {
            TraceContext.clear();
        }
    }
}
