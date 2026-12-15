package com.trademall.coupon;

import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.coupon.entity.Coupon;
import com.trademall.coupon.entity.UserCoupon;
import com.trademall.coupon.mapper.CouponMapper;
import com.trademall.coupon.mapper.UserCouponMapper;
import com.trademall.limiter.ChaosService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 营销域客户端（模拟跨服务调用，生产环境为 RPC/HTTP 调用营销中心）。
 * 下单链路通过熔断器调用本组件：
 *   - 业务校验失败（BizException）→ 下单失败，用户可见原因
 *   - 技术故障（chaos 注入/超时）→ 熔断降级，无优惠下单，保证核心链路可用
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponClient {

    private final UserCouponMapper userCouponMapper;
    private final CouponMapper couponMapper;
    private final ChaosService chaosService;

    /** 锁定结果 */
    public record LockResult(Long userCouponId, BigDecimal discountAmount) {
        public static LockResult none() {
            return new LockResult(null, BigDecimal.ZERO);
        }
    }

    public LockResult lock(Long userCouponId, Long userId, String orderNo, BigDecimal orderTotal) {
        // 混沌演练：模拟营销服务故障
        if (chaosService.isCouponFail()) {
            throw new RuntimeException("营销服务调用超时（混沌演练注入）");
        }
        UserCoupon uc = userCouponMapper.selectById(userCouponId);
        if (uc == null || !uc.getUserId().equals(userId)) {
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券不存在");
        }
        if (uc.getStatus() != Constants.UserCouponStatus.UNUSED) {
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券状态不可用");
        }
        Coupon coupon = couponMapper.selectById(uc.getCouponId());
        if (coupon == null || coupon.getStatus() != 1) {
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(coupon.getStartTime()) || now.isAfter(coupon.getEndTime())) {
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券不在有效期内");
        }
        if (orderTotal.compareTo(coupon.getThresholdAmount()) < 0) {
            throw new BizException(ResultCode.COUPON_ERROR,
                    "未达到满减门槛（满" + coupon.getThresholdAmount() + "可用）");
        }
        // 条件更新防并发：同一张券只能被一个订单锁定
        int rows = userCouponMapper.lockCoupon(userCouponId, userId, orderNo);
        if (rows == 0) {
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券已被使用");
        }
        log.info("优惠券锁定成功 userCouponId={} orderNo={} discount={}", userCouponId, orderNo, coupon.getDiscountAmount());
        return new LockResult(userCouponId, coupon.getDiscountAmount());
    }
}
