package com.trademall.trade.application.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.BizException;
import com.trademall.common.mq.MqEnvelope;
import com.trademall.common.mq.TraceContext;
import com.trademall.trade.application.SeckillOrderCreateAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * SECKILL_ORDER_CREATE 消费：秒杀异步建单（G4 全局事务）。
 * 业务失败（售罄/重复/下架）ack 丢弃不重试；技术异常抛出走 RocketMQ 重试 → %DLQ%。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(topic = "SECKILL_ORDER_CREATE", consumerGroup = "tm-trade-seckill-order-create",
        maxReconsumeTimes = 5, consumeThreadNumber = 10)
public class SeckillOrderCreateListener implements RocketMQListener<MessageExt> {

    private final SeckillOrderCreateAppService seckillOrderCreateAppService;
    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(MessageExt msg) {
        TraceContext.restore(msg.getUserProperty("traceId"));
        try {
            MqEnvelope envelope = objectMapper.readValue(msg.getBody(), MqEnvelope.class);
            JsonNode payload = objectMapper.valueToTree(envelope.getPayload());
            Long activityId = payload.get("activityId").asLong();
            Long userId = payload.get("userId").asLong();
            Long productId = payload.get("productId").asLong();
            BigDecimal seckillPrice = new BigDecimal(payload.get("seckillPrice").asText());
            seckillOrderCreateAppService.handle(activityId, userId, productId, seckillPrice);
        } catch (BizException e) {
            // 永久性业务失败：ack 丢弃（售罄/重复/商品下架）
            log.warn("秒杀建单业务拒绝，丢弃消息 bizKey={} err={}", msg.getKeys(), e.getMessage());
        } catch (Exception e) {
            log.error("SECKILL_ORDER_CREATE 消费失败 bizKey={}", msg.getKeys(), e);
            throw new RuntimeException("SECKILL_ORDER_CREATE 消费失败", e);
        } finally {
            TraceContext.clear();
        }
    }
}
