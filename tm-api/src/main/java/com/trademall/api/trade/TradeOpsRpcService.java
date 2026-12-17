package com.trademall.api.trade;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.trade.dto.AdminOverviewDTO;

import java.util.List;

/**
 * 交易中心 Ops RPC（管理端聚合；由 tm-trade 实现，网关 /api/admin/{overview,outbox/**,chaos/**} 落点）
 */
public interface TradeOpsRpcService {

    /** 运营总览：本域统计 + payment/marketing Ops 聚合（单项失败降级 0） */
    AdminOverviewDTO overview();

    List<DeadMessageDTO> listDeadOutbox();

    int requeueOutbox(Long id);

    ChaosStatusDTO chaosStatus();

    void resetChaos();
}
