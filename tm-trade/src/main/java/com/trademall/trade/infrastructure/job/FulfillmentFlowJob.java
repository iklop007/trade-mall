package com.trademall.trade.infrastructure.job;

import com.trademall.trade.application.FulfillmentAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 履约流转任务：模拟物流签收与交易完成。
 * 生产环境为物流轨迹系统回传签收状态 + 用户确认收货/超时自动确认。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FulfillmentFlowJob {

    private final FulfillmentAppService fulfillmentAppService;

    @Value("${trade.fulfill.sign-seconds}")
    private long signSeconds;

    @Value("${trade.fulfill.complete-seconds}")
    private long completeSeconds;

    @Scheduled(fixedDelay = 10_000)
    @SchedulerLock(name = "trade-fulfillment-flow", lockAtLeastFor = "PT5S", lockAtMostFor = "PT50S")
    public void flow() {
        int signed = fulfillmentAppService.signExpiredOrders(signSeconds);
        int completed = fulfillmentAppService.completeExpiredOrders(completeSeconds);
        if (signed > 0 || completed > 0) {
            log.info("履约流转任务：签收 {} 单，完成 {} 单", signed, completed);
        }
    }
}
