package com.trademall.seckill;

import com.trademall.seckill.mapper.SeckillActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 秒杀活动状态推进任务：按时间窗自动 未开始->进行中->已结束
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillStatusJob {

    private final SeckillActivityMapper activityMapper;

    @Scheduled(fixedDelay = 10_000)
    public void updateStatus() {
        int started = activityMapper.startActivities();
        int ended = activityMapper.endActivities();
        if (started > 0 || ended > 0) {
            log.info("秒杀活动状态推进：{} 个开始，{} 个结束", started, ended);
        }
    }
}
