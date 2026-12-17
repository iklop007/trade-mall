package com.trademall.payment.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.payment.application.local.PaymentLocalService;
import com.trademall.payment.application.tx.DuplicateCallbackSignal;
import com.trademall.payment.application.tx.OrderClosedSignal;
import com.trademall.payment.application.tx.PaymentAutoRefundTxService;
import com.trademall.payment.application.tx.PaymentCallbackTxService;
import com.trademall.payment.domain.payment.Payment;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 支付回调编排（无事务注解）：
 * 幂等三道防线 + 金额校验 + G2 全局事务 + G2b 关单自动退款（资损兜底）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentCallbackAppService {

    private final PaymentMapper paymentMapper;
    private final PaymentCallbackTxService callbackTxService;
    private final PaymentAutoRefundTxService autoRefundTxService;
    private final PaymentLocalService paymentLocalService;

    /**
     * 处理渠道支付成功回调。
     * @return "success" 应答渠道成功（含重复回调）；"fail" 拒绝入账（金额不一致等）
     */
    public String handleCallback(String payNo, String channelTradeNo, BigDecimal callbackAmount, String notifyBody) {
        Payment payment = paymentMapper.selectOne(new QueryWrapper<Payment>().eq("pay_no", payNo));
        if (payment == null) {
            log.error("回调对应支付单不存在 payNo={}", payNo);
            return "fail";
        }
        // 防线：已成功/已退款 → 幂等成功应答（不再推进）
        if (payment.getStatus() != Constants.PaymentStatus.WAIT_PAY) {
            return "success";
        }
        // 资损防控：金额校验，不一致拒绝入账并告警（渠道会重试，重试仍拒）
        if (callbackAmount == null || callbackAmount.compareTo(payment.getPayAmount()) != 0) {
            log.error("【资损告警】回调金额与应付金额不一致，拒绝入账 payNo={} 应付={} 回调={}",
                    payNo, payment.getPayAmount(), callbackAmount);
            paymentLocalService.recordRejected(new PaymentLocalService.AcceptCmd(
                    payNo, payment.getOrderNo(), payment.getChannel(), channelTradeNo,
                    notifyBody, payment.getPayAmount(), payment.getUserId()));
            return "fail";
        }
        PaymentLocalService.AcceptCmd cmd = new PaymentLocalService.AcceptCmd(
                payNo, payment.getOrderNo(), payment.getChannel(), channelTradeNo,
                notifyBody, payment.getPayAmount(), payment.getUserId());
        try {
            callbackTxService.handleGlobal(cmd);
        } catch (OrderClosedSignal e) {
            // 支付与关单并发：钱已收、单已关 -> 自动退款 + 告警（资损兜底）
            log.error("【资损告警】支付成功但订单已关闭，自动退款 orderNo={} payNo={}",
                    payment.getOrderNo(), payNo);
            try {
                autoRefundTxService.autoRefundGlobal(cmd, "RF" + payNo);
            } catch (Exception e2) {
                log.error("自动退款失败（对账兜底） payNo={}", payNo, e2);
                return "fail";
            }
            return "success";
        } catch (DuplicateCallbackSignal e) {
            return "success";
        } catch (BizException e) {
            log.error("回调处理业务失败 payNo={} err={}", payNo, e.getMessage());
            return "fail";
        } catch (Exception e) {
            log.error("回调处理异常 payNo={}", payNo, e);
            return "fail";
        }
        return "success";
    }
}
