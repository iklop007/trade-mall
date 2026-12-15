package com.trademall.limiter;

import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 混沌演练开关（故障注入）：
 * 用于大促前的故障演练与稳定性验证 ——
 *   - 营销服务故障注入：验证下单链路对营销的熔断降级
 *   - 支付渠道故障注入：验证支付失败与重试
 *   - 支付金额篡改注入：验证资损防控（回调金额校验拒付 + 对账发现差异）
 */
@Service
public class ChaosService {

    /** 营销服务故障开关（触发熔断降级演练） */
    private final AtomicBoolean couponFail = new AtomicBoolean(false);

    /** 支付渠道故障率 0-100（百分比） */
    private final AtomicInteger paymentFailRate = new AtomicInteger(0);

    /** 支付回调金额篡改开关（模拟渠道账单错误，验证资损防控） */
    private final AtomicBoolean paymentAmountTamper = new AtomicBoolean(false);

    public boolean isCouponFail() {
        return couponFail.get();
    }

    public void setCouponFail(boolean fail) {
        couponFail.set(fail);
    }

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

    public void resetAll() {
        couponFail.set(false);
        paymentFailRate.set(0);
        paymentAmountTamper.set(false);
    }
}
