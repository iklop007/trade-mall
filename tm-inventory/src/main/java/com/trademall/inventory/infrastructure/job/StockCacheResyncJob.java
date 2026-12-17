package com.trademall.inventory.infrastructure.job;

import com.trademall.inventory.infrastructure.cache.RedisStockCacheAdapter;
import com.trademall.inventory.infrastructure.persistence.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 库存缓存对账：每 60s 按 DB 重刷 Redis hash。
 * Redis 与 DB 之间无分布式事务，任何补偿遗漏都由本任务自愈（正确性始终在 DB）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockCacheResyncJob {

    private final StockMapper stockMapper;
    private final RedisStockCacheAdapter cacheAdapter;

    @Scheduled(fixedDelay = 60_000)
    @SchedulerLock(name = "inventory-stock-cache-resync", lockAtLeastFor = "PT10S", lockAtMostFor = "PT50S")
    public void resync() {
        try {
            int count = 0;
            for (var stock : stockMapper.selectList(null)) {
                cacheAdapter.warmup(stock);
                count++;
            }
            log.info("库存缓存重刷完成，共 {} 个 SKU", count);
        } catch (Exception e) {
            log.error("库存缓存重刷失败", e);
        }
    }
}
