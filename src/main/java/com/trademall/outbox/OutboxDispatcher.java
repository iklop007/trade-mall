package com.trademall.outbox;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.Constants;
import com.trademall.outbox.entity.OutboxMessage;
import com.trademall.outbox.mapper.OutboxMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息派发器：定时轮询本地消息表并投递给对应消费者。
 *
 * 可靠性设计：
 *   - 抢占式领取（claim 条件更新），多实例部署时消息不会重复投递
 *   - 消费失败指数退避重试（2^n 秒，封顶 120s），超过 max_retry 进入死信待人工介入
 *   - 消费方必须幂等（至少一次投递语义）
 *
 * 生产化映射：此处轮询派发对应 MQ 的 Push/Pull 消费，
 * 正式环境应使用 RocketMQ（事务消息 + 消费重试 + 死信队列）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxDispatcher {

    /** topic -> 消费者 */
    private final Map<String, OutboxConsumer> consumerMap = new HashMap<>();

    private final OutboxMapper outboxMapper;
    private final List<OutboxConsumer> consumers;

    /** 启动时注册 topic -> 消费者映射 */
    @PostConstruct
    public void init() {
        for (OutboxConsumer consumer : consumers) {
            consumerMap.put(consumer.topic(), consumer);
            log.info("注册消息消费者 topic={} -> {}", consumer.topic(), consumer.getClass().getSimpleName());
        }
    }

    /** 每 2 秒派发一轮 */
    @Scheduled(fixedDelay = 2000)
    public void dispatch() {
        QueryWrapper<OutboxMessage> qw = new QueryWrapper<>();
        qw.and(w -> w.eq("status", Constants.OutboxStatus.PENDING)
                        .le("next_retry_time", LocalDateTime.now()))
          .or(w -> w.eq("status", Constants.OutboxStatus.SENDING)
                        .le("next_retry_time", LocalDateTime.now()));
        qw.last("LIMIT 50");
        List<OutboxMessage> messages = outboxMapper.selectList(qw);
        for (OutboxMessage msg : messages) {
            processOne(msg);
        }
    }

    private void processOne(OutboxMessage msg) {
        // 抢占：多实例部署下只有抢到的实例处理
        int claimed = outboxMapper.claim(msg.getId());
        if (claimed == 0) {
            return;
        }
        OutboxConsumer consumer = consumerMap.get(msg.getTopic());
        if (consumer == null) {
            log.error("消息主题无消费者，进入死信 topic={} bizKey={}", msg.getTopic(), msg.getBizKey());
            outboxMapper.markDead(msg.getId());
            return;
        }
        try {
            consumer.consume(msg);
            outboxMapper.markConsumed(msg.getId());
            log.info("消息消费成功 topic={} bizKey={}", msg.getTopic(), msg.getBizKey());
        } catch (Exception e) {
            log.error("消息消费失败 topic={} bizKey={} retry={}", msg.getTopic(), msg.getBizKey(),
                    msg.getRetryCount(), e);
            if (msg.getRetryCount() >= msg.getMaxRetry()) {
                outboxMapper.markDead(msg.getId());
                log.error("消息进入死信，需人工介入 topic={} bizKey={}", msg.getTopic(), msg.getBizKey());
            } else {
                long delay = Math.min(1L << Math.min(msg.getRetryCount(), 7), 120);
                outboxMapper.markRetry(msg.getId(), delay, truncate(e.getMessage()));
            }
        }
    }

    private String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 500 ? s.substring(0, 500) : s;
    }
}
