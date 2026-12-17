package com.trademall.trade.infrastructure.rpc;

import com.trademall.api.marketing.CouponLockTccAction;
import com.trademall.api.marketing.CouponRpcService;
import com.trademall.api.marketing.CouponUseTccAction;
import com.trademall.api.marketing.SeckillRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 营销域防腐层（ACL）
 */
@Component
@RequiredArgsConstructor
public class MarketingFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private CouponRpcService couponRpcService;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private CouponLockTccAction couponLockTccAction;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private CouponUseTccAction couponUseTccAction;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private SeckillRpcService seckillRpcService;

    public CouponRpcService couponQuery() {
        return couponRpcService;
    }

    public CouponLockTccAction couponLock() {
        return couponLockTccAction;
    }

    public CouponUseTccAction couponUse() {
        return couponUseTccAction;
    }

    public SeckillRpcService seckill() {
        return seckillRpcService;
    }
}
