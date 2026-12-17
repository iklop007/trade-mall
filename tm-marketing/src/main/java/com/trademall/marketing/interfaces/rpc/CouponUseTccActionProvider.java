package com.trademall.marketing.interfaces.rpc;

import com.trademall.api.marketing.CouponUseTccAction;
import com.trademall.common.BizException;
import com.trademall.marketing.application.tcc.CouponUseAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;

/**
 * 优惠券核销 TCC 资源（G2 支付回调入账）。confirm 业务空操作。
 */
@LocalTCC
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class CouponUseTccActionProvider implements CouponUseTccAction {

    private final CouponUseAppService couponUseAppService;

    @Override
    public boolean use(BusinessActionContext ctx,
                       @BusinessActionContextParameter(paramName = "orderNo") String orderNo) throws BizException {
        return couponUseAppService.use(orderNo);
    }

    @Override
    public boolean commit(BusinessActionContext ctx) {
        return true;
    }

    @Override
    public boolean cancel(BusinessActionContext ctx) {
        String orderNo = (String) ctx.getActionContext("orderNo");
        return couponUseAppService.cancel(orderNo);
    }
}
