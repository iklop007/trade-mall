package com.trademall.common.mq;

import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.MessageConst;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.apache.rocketmq.spring.support.RocketMQHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * RocketMQ 发送器：
 *  - KEYS=bizKey：RocketMQ 侧按键索引与消费侧按键去重（配合消费端业务幂等）
 *  - user property traceId：跨服务还原全链路日志上下文
 */
@Component
@RequiredArgsConstructor
public class MqMessageSender {

    public static final String PROP_TRACE_ID = "traceId";

    private final RocketMQTemplate rocketMQTemplate;

    /**
     * 同步发送（body 为 MqEnvelope JSON 字符串），失败抛异常交由调用方（OutboxDispatcher）重试。
     */
    public SendResult send(String topic, String bizKey, String traceId, String jsonBody) {
        return rocketMQTemplate.syncSend(topic, MessageBuilder.withPayload(jsonBody)
                .setHeader(RocketMQHeaders.KEYS, bizKey)
                .setHeader(PROP_TRACE_ID, traceId == null ? "" : traceId)
                .setHeader(MessageConst.PROPERTY_KEYS, bizKey)
                .build());
    }
}
