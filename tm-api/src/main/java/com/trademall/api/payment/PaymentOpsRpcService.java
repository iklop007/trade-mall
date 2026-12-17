package com.trademall.api.payment;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 支付中心 Ops RPC（管理端聚合用）
 */
public interface PaymentOpsRpcService {

    BigDecimal todayPayAmount();

    long countOpenDiffs();

    long countDeadOutbox();

    List<DeadMessageDTO> listDeadOutbox();

    int requeueOutbox(Long id);

    ChaosStatusDTO getChaos();

    void setPaymentChaos(Integer failRate, Boolean tamper);

    void resetChaos();
}
