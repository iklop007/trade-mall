package com.trademall.order;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 超时未支付订单自动关闭任务（每 10 秒扫描）。
 * 生产环境对应 RocketMQ 延迟消息（下单 30 分钟后投递关单消息），
 * 延迟消息不可靠时由本任务作为兜底补偿，双保险保证库存及时释放。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutCloseJob {

    private final OrderService orderService;

    @Scheduled(fixedDelay = 10_000)
    public void closeTimeoutOrders() {
        orderService.closeTimeoutOrders();
    }
}
