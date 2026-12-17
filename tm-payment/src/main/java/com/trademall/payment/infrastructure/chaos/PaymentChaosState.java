package com.trademall.payment.infrastructure.chaos;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 混沌演练开关（支付域，进程内内存状态，单实例演示假设）：
 *  - paymentFailRate：渠道故障率 0-100
 *  - paymentAmountTamper：渠道账单/回调金额篡改为 0.01（资损防控演练）
 *  - callbackFailAfterConfirm：G2 在库存确认/券核销之后注入失败（回滚验证）
 *  - refundFail：G3 paymentRefund TCC try 注入失败（退款全局回滚验证）
 */
@Component
public class PaymentChaosState {

    private final AtomicInteger paymentFailRate = new AtomicInteger(0);
    private final AtomicBoolean paymentAmountTamper = new AtomicBoolean(false);
    private final AtomicBoolean callbackFailAfterConfirm = new AtomicBoolean(false);
    private final AtomicBoolean refundFail = new AtomicBoolean(false);

    public int getPaymentFailRate() {
        return paymentFailRate.get();
    }

    public void setPaymentFailRate(int rate) {
        paymentFailRate.set(Math.max(0, Math.min(100, rate)));
    }

    public boolean isPaymentAmountTamper() {
        return paymentAmountTamper.get();
    }

    public void setPaymentAmountTamper(boolean tamper) {
        paymentAmountTamper.set(tamper);
    }

    public boolean isCallbackFailAfterConfirm() {
        return callbackFailAfterConfirm.get();
    }

    public void setCallbackFailAfterConfirm(boolean fail) {
        callbackFailAfterConfirm.set(fail);
    }

    public boolean isRefundFail() {
        return refundFail.get();
    }

    public void setRefundFail(boolean fail) {
        refundFail.set(fail);
    }

    public void reset() {
        paymentFailRate.set(0);
        paymentAmountTamper.set(false);
        callbackFailAfterConfirm.set(false);
        refundFail.set(false);
    }
}
