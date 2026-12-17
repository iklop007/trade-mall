package com.trademall.trade.interfaces.rpc;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.trade.TradeOpsRpcService;
import com.trademall.api.trade.dto.AdminOverviewDTO;
import com.trademall.trade.application.TradeOpsAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.List;

@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class TradeOpsRpcProvider implements TradeOpsRpcService {

    private final TradeOpsAppService tradeOpsAppService;

    @Override
    public AdminOverviewDTO overview() {
        return tradeOpsAppService.overview();
    }

    @Override
    public List<DeadMessageDTO> listDeadOutbox() {
        return tradeOpsAppService.listDeadOutbox();
    }

    @Override
    public int requeueOutbox(Long id) {
        return tradeOpsAppService.requeueOutbox(id);
    }

    @Override
    public ChaosStatusDTO chaosStatus() {
        return tradeOpsAppService.chaosStatus();
    }

    @Override
    public void resetChaos() {
        tradeOpsAppService.resetChaos();
    }
}
