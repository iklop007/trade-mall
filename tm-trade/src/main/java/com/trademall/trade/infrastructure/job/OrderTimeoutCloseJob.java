package com.trademall.trade.infrastructure.job;

import com.trademall.trade.application.OrderAppService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 超时未支付订单自动关闭任务（每 10 秒扫描）。
 * 生产环境对应 RocketMQ 延迟消息（下单 30 分钟后投递关单消息），
 * 本任务作为兜底补偿，双保险保证库存及时释放。
 */
@Component
@RequiredArgsConstructor
public class OrderTimeoutCloseJob {

    private final OrderAppService orderAppService;

    @Scheduled(fixedDelay = 10_000)
    @SchedulerLock(name = "trade-order-timeout-close", lockAtLeastFor = "PT5S", lockAtMostFor = "PT50S")
    public void closeTimeoutOrders() {
        orderAppService.closeTimeoutOrders();
    }
}
