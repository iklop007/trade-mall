package com.trademall.inventory.infrastructure.rpc;

import com.trademall.api.trade.TradeRpcService;
import com.trademall.api.trade.dto.OrderStateDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 交易域防腐层（ACL）：库存对账任务查询订单状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TradeClient {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private TradeRpcService tradeRpcService;

    /**
     * 查询订单状态：返回 null 表示订单不存在；RPC 失败抛异常（调用方跳过本轮，避免误释放）。
     */
    public OrderStateDTO getOrderState(String orderNo) {
        try {
            return tradeRpcService.getOrderState(orderNo);
        } catch (Exception e) {
            log.warn("订单状态查询失败（调用方应跳过本轮对账） orderNo={} err={}", orderNo, e.getMessage());
            throw new IllegalStateException("订单状态查询失败", e);
        }
    }
}
