package com.trademall.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.Constants;
import com.trademall.outbox.entity.OutboxMessage;
import com.trademall.outbox.mapper.OutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 本地消息表发布器（Transactional Outbox 模式）：
 * 必须在业务事务内调用（@Transactional 方法中），
 * 消息与业务数据同库同事务提交 —— "业务成功则消息必达"。
 *
 * 生产化映射：本实现等价于 RocketMQ 事务消息 / Kafka Transactional Producer
 * + 兜底查回查，差异见 docs/04-分布式事务与最终一致性.md
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;

    @SneakyThrows
    public void publish(String topic, String bizKey, Object payload) {
        OutboxMessage msg = new OutboxMessage();
        msg.setTopic(topic);
        msg.setBizKey(bizKey);
        msg.setPayload(objectMapper.writeValueAsString(payload));
        msg.setStatus(Constants.OutboxStatus.PENDING);
        msg.setRetryCount(0);
        msg.setMaxRetry(5);
        msg.setNextRetryTime(LocalDateTime.now());
        outboxMapper.insert(msg);
        log.info("本地消息表写入成功 topic={} bizKey={}", topic, bizKey);
    }
}
