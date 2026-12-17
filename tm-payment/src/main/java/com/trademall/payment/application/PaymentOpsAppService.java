package com.trademall.payment.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.common.mq.outbox.OutboxMapper;
import com.trademall.common.mq.outbox.OutboxMessage;
import com.trademall.payment.domain.recon.ReconDiff;
import com.trademall.payment.infrastructure.chaos.PaymentChaosState;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import com.trademall.payment.infrastructure.persistence.mapper.ReconDiffMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 支付域 Ops（管理端聚合用）
 */
@Service
@RequiredArgsConstructor
public class PaymentOpsAppService {

    private final PaymentMapper paymentMapper;
    private final ReconDiffMapper reconDiffMapper;
    private final OutboxMapper outboxMapper;
    private final PaymentChaosState chaosState;

    public BigDecimal todayPayAmount() {
        return paymentMapper.sumTodayPayAmount();
    }

    public long countOpenDiffs() {
        return reconDiffMapper.selectCount(new QueryWrapper<ReconDiff>().eq("status", 0));
    }

    public long countDeadOutbox() {
        return outboxMapper.selectCount(new QueryWrapper<OutboxMessage>().eq("status", 3));
    }

    public List<DeadMessageDTO> listDeadOutbox() {
        return outboxMapper.selectList(new QueryWrapper<OutboxMessage>()
                        .eq("status", 3).orderByDesc("id").last("LIMIT 50"))
                .stream().map(m -> {
                    DeadMessageDTO dto = new DeadMessageDTO();
                    dto.setId(m.getId());
                    dto.setTopic(m.getTopic());
                    dto.setBizKey(m.getBizKey());
                    dto.setPayload(m.getPayload());
                    dto.setStatus(m.getStatus());
                    dto.setRetryCount(m.getRetryCount());
                    dto.setMaxRetry(m.getMaxRetry());
                    dto.setNextRetryTime(m.getNextRetryTime());
                    dto.setLastError(m.getLastError());
                    dto.setCreatedAt(m.getCreatedAt());
                    dto.setUpdatedAt(m.getUpdatedAt());
                    return dto;
                }).toList();
    }

    public int requeueOutbox(Long id) {
        return outboxMapper.requeue(id);
    }

    public ChaosStatusDTO getChaos() {
        ChaosStatusDTO dto = new ChaosStatusDTO();
        dto.setPaymentFailRate(chaosState.getPaymentFailRate());
        dto.setPaymentAmountTamper(chaosState.isPaymentAmountTamper());
        return dto;
    }

    public void setPaymentChaos(Integer failRate, Boolean tamper) {
        if (failRate != null) {
            chaosState.setPaymentFailRate(failRate);
        }
        if (tamper != null) {
            chaosState.setPaymentAmountTamper(tamper);
        }
    }

    public void setCallbackFailAfterConfirm(boolean fail) {
        chaosState.setCallbackFailAfterConfirm(fail);
    }

    public void setRefundFail(boolean fail) {
        chaosState.setRefundFail(fail);
    }

    public void resetChaos() {
        chaosState.reset();
    }
}
