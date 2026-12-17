package com.trademall.api.marketing;

import com.trademall.common.BizException;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;
import org.apache.seata.rm.tcc.api.TwoPhaseBusinessAction;

/**
 * 优惠券核销 TCC 资源（G2 支付回调入账）：
 * try 用户券 LOCKED→USED（按 orderNo），cancel 逆迁移（USED→LOCKED）。
 * 无券订单调用时为幂等 no-op（0 行即成功）。
 */
@LocalTCC
public interface CouponUseTccAction {

    @TwoPhaseBusinessAction(name = "couponUse", commitMethod = "commit", rollbackMethod = "cancel", useTCCFence = true)
    boolean use(BusinessActionContext ctx,
                @BusinessActionContextParameter(paramName = "orderNo") String orderNo) throws BizException;

    boolean commit(BusinessActionContext ctx);

    boolean cancel(BusinessActionContext ctx);
}
