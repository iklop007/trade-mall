package com.trademall.marketing.application;

import com.trademall.marketing.infrastructure.persistence.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 关单释放优惠券（ORDER_CLOSED 消费）：LOCKED→UNUSED，按订单号条件更新，幂等。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponReleaseAppService {

    private final UserCouponMapper userCouponMapper;

    @Transactional(rollbackFor = Exception.class)
    public int releaseByOrder(String orderNo) {
        int rows = userCouponMapper.releaseByOrderNo(orderNo);
        if (rows > 0) {
            log.info("关单释放优惠券 orderNo={}", orderNo);
        }
        return rows;
    }
}
