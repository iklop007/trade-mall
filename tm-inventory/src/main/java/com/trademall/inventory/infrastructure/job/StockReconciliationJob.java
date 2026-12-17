package com.trademall.inventory.infrastructure.job;

import com.trademall.api.trade.dto.OrderStateDTO;
import com.trademall.common.Constants;
import com.trademall.inventory.application.StockReleaseAppService;
import com.trademall.inventory.domain.StockReservation;
import com.trademall.inventory.domain.StockReservationRepository;
import com.trademall.inventory.infrastructure.rpc.TradeClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 库存预占对账（兜底）：ORDER_CLOSED 消息丢失/消费失败的最终防线。
 * 扫描 1 小时前仍处 RESERVED 的台账行，经 Dubbo 查询订单状态：
 * 订单不存在 / 已关闭 / 已退款 → 释放预扣。订单仍待支付则保留。
 * RPC 失败跳过本轮（宁可下轮再对，不可误释放）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockReconciliationJob {

    private static final int SCAN_LIMIT = 100;

    private final StockReservationRepository reservationRepository;
    private final StockReleaseAppService stockReleaseAppService;
    private final TradeClient tradeClient;

    @Scheduled(fixedDelay = 60_000)
    @SchedulerLock(name = "inventory-stock-reconciliation", lockAtLeastFor = "PT10S", lockAtMostFor = "PT50S")
    public void reconcile() {
        List<StockReservation> expired = reservationRepository.listExpiredReserved(
                Constants.StockReservationStatus.RESERVED, LocalDateTime.now().minusHours(1), SCAN_LIMIT);
        Set<String> orderNos = expired.stream().map(StockReservation::getOrderNo).collect(Collectors.toSet());
        for (String orderNo : orderNos) {
            OrderStateDTO order;
            try {
                order = tradeClient.getOrderState(orderNo);
            } catch (Exception e) {
                continue; // RPC 失败：跳过本轮（宁可下轮再对，不可误释放）
            }
            // 订单不存在 或 非待支付（已关闭/已退款等）：兜底释放
            if (order.getStatus() == null || order.getStatus() != 10) {
                log.warn("库存对账发现无主预扣，释放 orderNo={} status={}", orderNo, order.getStatus());
                stockReleaseAppService.releaseByOrder(orderNo, "库存对账兜底释放");
            }
        }
    }
}
