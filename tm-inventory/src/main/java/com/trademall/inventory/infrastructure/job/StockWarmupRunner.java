package com.trademall.inventory.infrastructure.job;

import com.trademall.inventory.infrastructure.cache.RedisStockCacheAdapter;
import com.trademall.inventory.infrastructure.persistence.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动预热：全量库存 DB → Redis（应对缓存失效/重启）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockWarmupRunner implements ApplicationRunner {

    private final StockMapper stockMapper;
    private final RedisStockCacheAdapter cacheAdapter;

    @Override
    public void run(ApplicationArguments args) {
        try {
            stockMapper.selectList(null).forEach(cacheAdapter::warmup);
            log.info("库存预热完成");
        } catch (Exception e) {
            log.error("库存预热失败（缓存缺失时按需懒加载）", e);
        }
    }
}
