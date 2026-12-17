package com.trademall.api.marketing;

import com.trademall.api.marketing.dto.CouponEvaluateDTO;
import com.trademall.common.BizException;

import java.math.BigDecimal;

/**
 * 优惠券 RPC：下单前只读评估（锁券/核销走 TCC Action）。
 */
public interface CouponRpcService {

    /**
     * 评估券可用性并返回优惠金额（不修改数据）。
     * @throws BizException 券不存在/不可用/未达门槛等（业务拒绝，不算技术故障）
     */
    CouponEvaluateDTO evaluate(Long userCouponId, Long userId, BigDecimal orderTotal) throws BizException;
}
