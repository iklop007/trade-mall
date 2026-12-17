package com.trademall.payment.application.local;

import com.trademall.common.Constants;
import com.trademall.common.mq.outbox.OutboxPublisher;
import com.trademall.payment.application.tx.DuplicateCallbackSignal;
import com.trademall.payment.domain.payment.Payment;
import com.trademall.payment.domain.payment.PaymentCallbackLog;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentCallbackLogMapper;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * 支付本地写服务（G2/G2b 内的 AT 分支，全局回滚自动 undo）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentLocalService {

    private final PaymentMapper paymentMapper;
    private final PaymentCallbackLogMapper callbackLogMapper;
    private final OutboxPublisher outboxPublisher;

    public record AcceptCmd(String payNo, String orderNo, Integer channel, String channelTradeNo,
                            String notifyBody, java.math.BigDecimal payAmount, Long userId) {
    }

    /** G2 第一步：回调日志 + 支付单 1→2（同本地事务/AT 分支） */
    @Transactional(rollbackFor = Exception.class)
    public void recordAccepted(AcceptCmd cmd) {
        try {
            PaymentCallbackLog logRow = new PaymentCallbackLog();
            logRow.setPayNo(cmd.payNo());
            logRow.setChannel(cmd.channel());
            logRow.setChannelTradeNo(cmd.channelTradeNo());
            logRow.setNotifyBody(cmd.notifyBody());
            logRow.setResult(1);
            callbackLogMapper.insert(logRow);
        } catch (DuplicateKeyException e) {
            log.info("重复回调，幂等拦截 payNo={} channelTradeNo={}", cmd.payNo(), cmd.channelTradeNo());
            throw new DuplicateCallbackSignal();
        }
        int payRows = paymentMapper.markSuccess(cmd.payNo(), cmd.channelTradeNo());
        if (payRows == 0) {
            throw new DuplicateCallbackSignal();
        }
    }

    /** G2 最后一步：PAY_SUCCESS 消息与支付结果同全局事务 */
    @Transactional(rollbackFor = Exception.class)
    public void publishPaySuccess(String payNo, String orderNo, Long userId, java.math.BigDecimal amount) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderNo", orderNo);
        payload.put("userId", userId);
        payload.put("payNo", payNo);
        payload.put("payAmount", amount);
        outboxPublisher.publish(Constants.MqTopics.PAY_SUCCESS, orderNo, payload);
    }

    /** G2b：回调日志 + 支付单 1→2→4（一步到位，本地 AT 分支） */
    @Transactional(rollbackFor = Exception.class)
    public void recordAcceptedAndRefund(AcceptCmd cmd, String refundNo) {
        try {
            PaymentCallbackLog logRow = new PaymentCallbackLog();
            logRow.setPayNo(cmd.payNo());
            logRow.setChannel(cmd.channel());
            logRow.setChannelTradeNo(cmd.channelTradeNo());
            logRow.setNotifyBody(cmd.notifyBody());
            logRow.setResult(1);
            callbackLogMapper.insert(logRow);
        } catch (DuplicateKeyException e) {
            throw new DuplicateCallbackSignal();
        }
        int rows = paymentMapper.markSuccessAndRefunded(cmd.payNo(), cmd.channelTradeNo(), refundNo);
        if (rows == 0) {
            // 已被处理过（重复回调/并发）：幂等返回
            Payment fresh = paymentMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Payment>()
                            .eq("pay_no", cmd.payNo()));
            if (fresh != null && fresh.getStatus() == Constants.PaymentStatus.REFUNDED) {
                return;
            }
            throw new DuplicateCallbackSignal();
        }
        log.info("支付成功但订单已关闭：自动退款入账 payNo={} refundNo={}", cmd.payNo(), refundNo);
    }

    /** 金额不符：拒绝入账（本地小事务，直接落库 result=0，不参与 G2） */
    @Transactional(rollbackFor = Exception.class)
    public void recordRejected(AcceptCmd cmd) {
        try {
            PaymentCallbackLog logRow = new PaymentCallbackLog();
            logRow.setPayNo(cmd.payNo());
            logRow.setChannel(cmd.channel());
            logRow.setChannelTradeNo(cmd.channelTradeNo());
            logRow.setNotifyBody(cmd.notifyBody());
            logRow.setResult(0);
            callbackLogMapper.insert(logRow);
        } catch (DuplicateKeyException e) {
            log.warn("拒绝回调日志重复落库（幂等跳过） payNo={}", cmd.payNo());
        }
    }
}
