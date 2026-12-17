package com.trademall.payment.interfaces.rpc;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.payment.PaymentOpsRpcService;
import com.trademall.payment.application.PaymentOpsAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.math.BigDecimal;
import java.util.List;

@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class PaymentOpsRpcProvider implements PaymentOpsRpcService {

    private final PaymentOpsAppService paymentOpsAppService;

    @Override
    public BigDecimal todayPayAmount() {
        return paymentOpsAppService.todayPayAmount();
    }

    @Override
    public long countOpenDiffs() {
        return paymentOpsAppService.countOpenDiffs();
    }

    @Override
    public long countDeadOutbox() {
        return paymentOpsAppService.countDeadOutbox();
    }

    @Override
    public List<DeadMessageDTO> listDeadOutbox() {
        return paymentOpsAppService.listDeadOutbox();
    }

    @Override
    public int requeueOutbox(Long id) {
        return paymentOpsAppService.requeueOutbox(id);
    }

    @Override
    public ChaosStatusDTO getChaos() {
        return paymentOpsAppService.getChaos();
    }

    @Override
    public void setPaymentChaos(Integer failRate, Boolean tamper) {
        paymentOpsAppService.setPaymentChaos(failRate, tamper);
    }

    @Override
    public void resetChaos() {
        paymentOpsAppService.resetChaos();
    }
}
