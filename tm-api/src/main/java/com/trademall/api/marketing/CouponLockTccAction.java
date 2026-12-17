package com.trademall.api.marketing;

import com.trademall.common.BizException;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;
import org.apache.seata.rm.tcc.api.TwoPhaseBusinessAction;

import java.math.BigDecimal;

/**
 * 优惠券锁定 TCC 资源（G1 下单）：
 * try 用户券 UNUSED→LOCKED（绑定 orderNo），cancel 释放回 UNUSED。
 * confirm 为业务空操作，由 fence 保证幂等。
 */
@LocalTCC
public interface CouponLockTccAction {

    @TwoPhaseBusinessAction(name = "couponLock", commitMethod = "commit", rollbackMethod = "cancel", useTCCFence = true)
    boolean lock(BusinessActionContext ctx,
                 @BusinessActionContextParameter(paramName = "userCouponId") Long userCouponId,
                 Long userId,
                 @BusinessActionContextParameter(paramName = "orderNo") String orderNo,
                 BigDecimal orderTotal) throws BizException;

    boolean commit(BusinessActionContext ctx);

    boolean cancel(BusinessActionContext ctx);
}
