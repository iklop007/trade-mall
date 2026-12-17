package com.trademall.marketing.application.tcc;

import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.marketing.domain.coupon.UserCoupon;
import com.trademall.marketing.infrastructure.persistence.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 优惠券锁定 TCC 业务逻辑（G1 下单）：
 * try 用户券 UNUSED→LOCKED（绑定 orderNo，条件更新防并发）；cancel 释放回 UNUSED。
 * confirm 业务空操作（fence 保证幂等）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponLockAppService {

    private final UserCouponMapper userCouponMapper;

    @Transactional(rollbackFor = Exception.class)
    public boolean lock(Long userCouponId, Long userId, String orderNo, BigDecimal orderTotal) {
        int rows = userCouponMapper.lockCoupon(userCouponId, userId, orderNo);
        if (rows == 0) {
            // 幂等：同一订单已锁定成功（重试/重复调用）则跳过，否则拒绝
            UserCoupon existing = userCouponMapper.selectById(userCouponId);
            if (existing != null
                    && orderNo.equals(existing.getOrderNo())
                    && existing.getStatus() == Constants.UserCouponStatus.LOCKED) {
                log.info("优惠券已锁定，幂等跳过 userCouponId={} orderNo={}", userCouponId, orderNo);
                return true;
            }
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券已被使用");
        }
        log.info("优惠券锁定成功 userCouponId={} orderNo={}", userCouponId, orderNo);
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(Long userCouponId, String orderNo) {
        int rows = userCouponMapper.releaseCoupon(userCouponId, orderNo);
        if (rows == 0) {
            log.warn("优惠券释放影响行数为0（可能已处理） userCouponId={} orderNo={}", userCouponId, orderNo);
            return true; // 幂等
        }
        log.info("优惠券释放成功 userCouponId={} orderNo={}", userCouponId, orderNo);
        return true;
    }
}
