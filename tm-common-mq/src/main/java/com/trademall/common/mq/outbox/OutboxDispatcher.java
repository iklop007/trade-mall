package com.trademall.common.mq.outbox;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.mq.MqMessageSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 本地消息派发器：每 2 秒扫描 t_outbox 并投递到 RocketMQ。
 *
 * 可靠性设计：
 *  - 抢占式领取（claim 带 30s 租约），多实例部署不重复投递（消费者幂等兜底）
 *  - 失败指数退避 min(2^n, 120)s，超过 max_retry 进死信（管理端 requeue 重投）
 *  - ShedLock 降低多实例轮询竞争
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxDispatcher {

    private static final int SCAN_LIMIT = 50;

    private final OutboxMapper outboxMapper;
    private final MqMessageSender mqMessageSender;

    @Scheduled(fixedDelay = 2000)
    @SchedulerLock(name = "outbox-dispatch", lockAtLeastFor = "PT1S", lockAtMostFor = "PT50S")
    public void dispatch() {
        List<OutboxMessage> pending = outboxMapper.selectList(new QueryWrapper<OutboxMessage>()
                .and(w -> w.eq("status", 0).or().eq("status", 1))
                .le("next_retry_time", LocalDateTime.now())
                .orderByAsc("id")
                .last("LIMIT " + SCAN_LIMIT));
        for (OutboxMessage msg : pending) {
            processOne(msg);
        }
    }

    private void processOne(OutboxMessage msg) {
        // 抢占（租约 30s）；抢占失败说明其他实例在处理，跳过
        if (outboxMapper.claim(msg.getId()) == 0) {
            return;
        }
        String traceId = extractTraceId(msg.getPayload());
        try {
            mqMessageSender.send(msg.getTopic(), msg.getBizKey(), traceId, msg.getPayload());
            outboxMapper.markSent(msg.getId());
            log.info("消息投递成功 topic={} bizKey={}", msg.getTopic(), msg.getBizKey());
        } catch (Exception e) {
            log.error("消息投递失败 topic={} bizKey={} err={}", msg.getTopic(), msg.getBizKey(), e.getMessage());
            int retried = msg.getRetryCount() == null ? 1 : msg.getRetryCount() + 1;
            if (retried >= msg.getMaxRetry()) {
                outboxMapper.markDead(msg.getId(), truncate(e.getMessage()));
                log.error("消息进入死信 topic={} bizKey={}", msg.getTopic(), msg.getBizKey());
            } else {
                outboxMapper.markRetry(msg.getId(), backoffSeconds(retried), truncate(e.getMessage()));
            }
        }
    }

    /** 指数退避：min(2^n, 120)s */
    private int backoffSeconds(int retried) {
        return Math.min(1 << Math.min(retried, 7), 120);
    }

    private String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 490 ? s.substring(0, 490) : s;
    }

    private String extractTraceId(String payload) {
        // payload 为 MqEnvelope JSON，用轻量方式提取 traceId 字段（避免依赖反序列化类型）
        int idx = payload.indexOf("\"traceId\"");
        if (idx < 0) {
            return null;
        }
        int colon = payload.indexOf(':', idx);
        int start = payload.indexOf('"', colon) + 1;
        int end = payload.indexOf('"', start);
        return payload.substring(start, end);
    }
}
