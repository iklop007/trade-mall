package com.trademall.marketing.infrastructure.job;

import com.trademall.marketing.infrastructure.cache.RedisSeckillCache;
import com.trademall.marketing.infrastructure.persistence.mapper.SeckillActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 秒杀库存 Redis 对账：按 stock_total - stock_sold 重刷，自愈 DB 兜底拦截后的 Redis 偏差。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillStockSyncJob {

    private final SeckillActivityMapper activityMapper;
    private final RedisSeckillCache seckillCache;

    @Scheduled(fixedDelay = 30_000)
    @SchedulerLock(name = "marketing-seckill-stock-sync", lockAtLeastFor = "PT5S", lockAtMostFor = "PT50S")
    public void sync() {
        activityMapper.selectList(null).forEach(seckillCache::warmActivity);
    }
}
