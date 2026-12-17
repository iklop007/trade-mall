package com.trademall.payment.infrastructure.job;

import com.trademall.payment.application.ReconService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * T+1 对账任务：每日凌晨 2 点对前一日进行支付对账（ShedLock 多实例互斥 + 服务内幂等）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReconDailyJob {

    private final ReconService reconService;

    @Scheduled(cron = "0 0 2 * * ?")
    @SchedulerLock(name = "payment-recon-daily", lockAtLeastFor = "PT1M", lockAtMostFor = "PT30M")
    public void dailyRecon() {
        log.info("T+1 对账任务启动 bizDate={}", LocalDate.now().minusDays(1));
        reconService.runRecon(LocalDate.now().minusDays(1));
    }
}
