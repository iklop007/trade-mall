package com.trademall.payment.infrastructure.rpc;

import com.trademall.api.trade.TradeRpcService;
import com.trademall.api.trade.dto.OrderBriefDTO;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 交易域防腐层（ACL）：收银台订单校验 + G2/G2b 内的 AT 分支调用。
 */
@Component
@RequiredArgsConstructor
public class TradeFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private TradeRpcService tradeRpcService;

    public TradeRpcService trade() {
        return tradeRpcService;
    }

    public OrderBriefDTO getOrderBrief(String orderNo) {
        return tradeRpcService.getOrderBrief(orderNo);
    }
}
