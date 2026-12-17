package com.trademall.payment.infrastructure.rpc;

import com.trademall.api.marketing.CouponUseTccAction;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 营销域防腐层（ACL）：G2 支付入账的优惠券核销 TCC 分支。
 */
@Component
@RequiredArgsConstructor
public class MarketingFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private CouponUseTccAction couponUseTccAction;

    public CouponUseTccAction couponUse() {
        return couponUseTccAction;
    }
}
