package com.trademall.marketing.application.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.mq.MqEnvelope;
import com.trademall.common.mq.TraceContext;
import com.trademall.marketing.application.CouponReleaseAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * ORDER_CLOSED 消费：关单释放优惠券（LOCKED→UNUSED，按订单号条件更新，幂等）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(topic = "ORDER_CLOSED", consumerGroup = "tm-marketing-order-closed",
        maxReconsumeTimes = 5, consumeThreadNumber = 10)
public class OrderClosedCouponListener implements RocketMQListener<MessageExt> {

    private final CouponReleaseAppService couponReleaseAppService;
    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(MessageExt msg) {
        TraceContext.restore(msg.getUserProperty("traceId"));
        try {
            MqEnvelope envelope = objectMapper.readValue(msg.getBody(), MqEnvelope.class);
            JsonNode payload = objectMapper.valueToTree(envelope.getPayload());
            String orderNo = payload.get("orderNo").asText();
            couponReleaseAppService.releaseByOrder(orderNo);
        } catch (Exception e) {
            log.error("ORDER_CLOSED 消费失败 bizKey={}", msg.getKeys(), e);
            throw new RuntimeException("ORDER_CLOSED 消费失败", e);
        } finally {
            TraceContext.clear();
        }
    }
}
