package com.trademall.marketing.infrastructure.chaos;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 混沌演练开关（营销域，进程内内存状态，单实例演示假设）：
 * couponFail=true 时券评估/锁定抛技术异常，验证交易域熔断降级（无优惠下单）。
 */
@Component
public class MarketingChaosState {

    private final AtomicBoolean couponFail = new AtomicBoolean(false);

    public boolean isCouponFail() {
        return couponFail.get();
    }

    public void setCouponFail(boolean fail) {
        couponFail.set(fail);
    }

    public void reset() {
        couponFail.set(false);
    }
}
