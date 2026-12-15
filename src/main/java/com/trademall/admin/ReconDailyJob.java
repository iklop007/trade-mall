package com.trademall.admin;

import com.trademall.recon.ReconService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * T+1 对账任务：每日凌晨 2 点对前一日进行支付对账。
 * 生产环境对账结果会接入告警平台（差异>0 即告警）+ 工单系统流转。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReconDailyJob {

    private final ReconService reconService;

    @Scheduled(cron = "0 0 2 * * ?")
    public void dailyRecon() {
        log.info("T+1 对账任务启动 bizDate={}", LocalDate.now().minusDays(1));
        reconService.runRecon(LocalDate.now().minusDays(1));
    }
}
