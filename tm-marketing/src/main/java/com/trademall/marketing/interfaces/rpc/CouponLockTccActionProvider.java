package com.trademall.marketing.interfaces.rpc;

import com.trademall.api.marketing.CouponLockTccAction;
import com.trademall.common.BizException;
import com.trademall.marketing.application.tcc.CouponLockAppService;
import com.trademall.marketing.infrastructure.chaos.MarketingChaosState;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;

import java.math.BigDecimal;

/**
 * 优惠券锁定 TCC 资源（G1 下单）。confirm 业务空操作（fence 保证幂等/防悬挂）。
 */
@LocalTCC
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class CouponLockTccActionProvider implements CouponLockTccAction {

    private final CouponLockAppService couponLockAppService;
    private final MarketingChaosState chaosState;

    @Override
    public boolean lock(BusinessActionContext ctx,
                        @BusinessActionContextParameter(paramName = "userCouponId") Long userCouponId, Long userId,
                        @BusinessActionContextParameter(paramName = "orderNo") String orderNo, BigDecimal orderTotal) throws BizException {
        if (chaosState.isCouponFail()) {
            throw new RuntimeException("营销服务锁定超时（混沌演练注入）");
        }
        return couponLockAppService.lock(userCouponId, userId, orderNo, orderTotal);
    }

    @Override
    public boolean commit(BusinessActionContext ctx) {
        return true;
    }

    @Override
    public boolean cancel(BusinessActionContext ctx) {
        Long userCouponId = (Long) ctx.getActionContext("userCouponId");
        String orderNo = (String) ctx.getActionContext("orderNo");
        return couponLockAppService.cancel(userCouponId, orderNo);
    }
}
