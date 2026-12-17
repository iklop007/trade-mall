package com.trademall.api.marketing;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;

import java.util.List;

/**
 * 营销中心 Ops RPC（管理端聚合用）
 */
public interface MarketingOpsRpcService {

    long countCouponPending();

    long countDeadOutbox();

    List<DeadMessageDTO> listDeadOutbox();

    int requeueOutbox(Long id);

    ChaosStatusDTO getChaos();

    void setCouponChaos(boolean fail);

    void resetChaos();
}
