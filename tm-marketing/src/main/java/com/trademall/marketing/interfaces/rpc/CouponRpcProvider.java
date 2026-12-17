package com.trademall.marketing.interfaces.rpc;

import com.trademall.api.marketing.CouponRpcService;
import com.trademall.api.marketing.dto.CouponEvaluateDTO;
import com.trademall.common.BizException;
import com.trademall.marketing.application.CouponAppService;
import com.trademall.marketing.infrastructure.chaos.MarketingChaosState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;

import java.math.BigDecimal;

/**
 * 优惠券 RPC：只读评估。
 * 混沌演练：couponFail=true 时抛技术异常（模拟营销服务故障，交易域熔断降级）。
 */
@Slf4j
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class CouponRpcProvider implements CouponRpcService {

    private final CouponAppService couponAppService;
    private final MarketingChaosState chaosState;

    @Override
    public CouponEvaluateDTO evaluate(Long userCouponId, Long userId, BigDecimal orderTotal) throws BizException {
        if (chaosState.isCouponFail()) {
            throw new RuntimeException("营销服务调用超时（混沌演练注入）");
        }
        return couponAppService.evaluate(userCouponId, userId, orderTotal);
    }
}
