package com.trademall.payment.application.tcc;

import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.payment.domain.payment.Payment;
import com.trademall.payment.infrastructure.chaos.PaymentChaosState;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 支付退款 TCC 业务逻辑（G3 退款审核通过）：
 * try 支付单 SUCCESS→REFUNDED（记录 refundNo）；cancel 逆迁移（REFUNDED→SUCCESS）。
 * 注意 G2b（关单自动退款）不走本 TCC —— 在 payment 本地 AT 事务内完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentRefundAppService {

    private final PaymentMapper paymentMapper;
    private final PaymentChaosState chaosState;

    @Transactional(rollbackFor = Exception.class)
    public boolean refund(String payNo, String refundNo, BigDecimal amount) {
        if (chaosState.isRefundFail()) {
            throw new RuntimeException("支付退款混沌演练注入失败（验证 G3 回滚）");
        }
        int rows = paymentMapper.markRefundedWithRefundNo(payNo, refundNo);
        if (rows == 0) {
            Payment existing = paymentMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Payment>()
                            .eq("pay_no", payNo));
            if (existing != null && existing.getStatus() == Constants.PaymentStatus.REFUNDED
                    && refundNo.equals(existing.getRefundNo())) {
                log.info("支付单已退款，幂等跳过 payNo={} refundNo={}", payNo, refundNo);
                return true;
            }
            throw new BizException(ResultCode.REFUND_ERROR, "支付单状态不允许退款");
        }
        log.info("支付退款成功 payNo={} refundNo={} amount={}", payNo, refundNo, amount);
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(String payNo, String refundNo) {
        int rows = paymentMapper.revertRefunded(payNo, refundNo);
        if (rows == 0) {
            return true; // 幂等：无退款记录可回退
        }
        log.info("支付退款回退成功 payNo={} refundNo={}", payNo, refundNo);
        return true;
    }
}
