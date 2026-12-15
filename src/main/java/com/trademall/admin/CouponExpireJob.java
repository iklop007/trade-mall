package com.trademall.admin;

import com.trademall.coupon.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 优惠券过期任务：未使用且超过有效期的用户券批量置为已过期
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponExpireJob {

    private final UserCouponMapper userCouponMapper;

    @Scheduled(fixedDelay = 60_000)
    public void expire() {
        int rows = userCouponMapper.expireByTime();
        if (rows > 0) {
            log.info("优惠券过期处理 {} 张", rows);
        }
    }
}
