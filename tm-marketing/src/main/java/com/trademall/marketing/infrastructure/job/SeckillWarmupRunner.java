package com.trademall.marketing.infrastructure.job;

import com.trademall.marketing.application.SeckillAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动预热：秒杀活动库存载入 Redis
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillWarmupRunner implements ApplicationRunner {

    private final SeckillAppService seckillAppService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            seckillAppService.warmActivities();
        } catch (Exception e) {
            log.error("秒杀库存预热失败（按需懒加载兜底）", e);
        }
    }
}
