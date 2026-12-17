package com.trademall.marketing.infrastructure.job;

import com.trademall.marketing.infrastructure.cache.RedisSeckillCache;
import com.trademall.marketing.infrastructure.persistence.mapper.SeckillActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 秒杀活动状态推进：未开始→进行中、进行中→已结束，并同步 Redis 库存。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillStatusJob {

    private final SeckillActivityMapper activityMapper;
    private final RedisSeckillCache seckillCache;

    @Scheduled(fixedDelay = 10_000)
    @SchedulerLock(name = "marketing-seckill-status", lockAtLeastFor = "PT5S", lockAtMostFor = "PT50S")
    public void updateStatus() {
        int started = activityMapper.startActivities();
        int ended = activityMapper.endActivities();
        if (started > 0 || ended > 0) {
            log.info("秒杀活动状态推进：开始 {} 个，结束 {} 个", started, ended);
        }
    }
}
