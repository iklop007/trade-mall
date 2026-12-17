package com.trademall.common.mq.outbox;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.mq.MqEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 本地消息发布器：必须在业务本地事务（或 AT 分支 / TCC try 本地事务）内调用，
 * 与业务数据同事务提交，事务回滚时消息一并撤销。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final OutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;

    public void publish(String topic, String bizKey, Object payload) {
        long eventId = IdWorker.getId();
        MqEnvelope envelope = new MqEnvelope(
                String.valueOf(eventId), topic, bizKey,
                LocalDateTime.now().format(FMT), MDC.get("traceId"), payload);
        OutboxMessage msg = new OutboxMessage();
        msg.setId(eventId);
        msg.setTopic(topic);
        msg.setBizKey(bizKey);
        msg.setPayload(toJson(envelope));
        msg.setStatus(0);
        msg.setRetryCount(0);
        msg.setMaxRetry(5);
        msg.setNextRetryTime(LocalDateTime.now());
        msg.setLastError("");
        msg.setCreatedAt(LocalDateTime.now());
        msg.setUpdatedAt(LocalDateTime.now());
        try {
            outboxMapper.insert(msg);
        } catch (DuplicateKeyException e) {
            // 同 (topic, biz_key) 消息已存在：幂等跳过（业务侧应保证 bizKey 唯一）
            log.warn("消息已存在，跳过发布 topic={} bizKey={}", topic, bizKey);
        }
    }

    private String toJson(MqEnvelope envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("消息序列化失败 topic=" + envelope.getTopic(), e);
        }
    }
}
