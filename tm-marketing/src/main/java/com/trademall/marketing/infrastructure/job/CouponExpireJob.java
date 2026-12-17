package com.trademall.marketing.infrastructure.job;

import com.trademall.marketing.infrastructure.persistence.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 优惠券过期任务：未使用且超期的券置为已过期(4)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponExpireJob {

    private final UserCouponMapper userCouponMapper;

    @Scheduled(fixedDelay = 60_000)
    @SchedulerLock(name = "marketing-coupon-expire", lockAtLeastFor = "PT10S", lockAtMostFor = "PT50S")
    public void expire() {
        int rows = userCouponMapper.expireByTime();
        if (rows > 0) {
            log.info("优惠券过期任务处理 {} 张", rows);
        }
    }
}
