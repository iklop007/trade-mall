package com.trademall.admin;

import com.trademall.seckill.SeckillService;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动预热：商品库存 + 秒杀活动库存载入 Redis。
 * 大促场景下预热是标配 —— 避免流量到来时缓存冷启动击穿 DB。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockWarmupRunner implements ApplicationRunner {

    private final StockService stockService;
    private final SeckillService seckillService;

    @Override
    public void run(ApplicationArguments args) {
        stockService.warmupAll();
        seckillService.warmActivities();
    }
}
