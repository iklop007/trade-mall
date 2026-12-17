package com.trademall.marketing.application.tcc;

import com.trademall.marketing.infrastructure.persistence.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 优惠券核销 TCC 业务逻辑（G2 支付回调入账）：
 * try 用户券 LOCKED→USED（按 orderNo 条件更新）；cancel 逆迁移（USED→LOCKED）。
 * 无券订单调用时 0 行即成功（幂等 no-op）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponUseAppService {

    private final UserCouponMapper userCouponMapper;

    @Transactional(rollbackFor = Exception.class)
    public boolean use(String orderNo) {
        int rows = userCouponMapper.useCouponByOrderNo(orderNo);
        if (rows == 0) {
            // 无券或已核销：幂等 no-op
            return true;
        }
        log.info("优惠券核销成功 orderNo={}", orderNo);
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(String orderNo) {
        int rows = userCouponMapper.revertUseByOrderNo(orderNo);
        if (rows == 0) {
            return true; // 幂等：无核销记录可回退
        }
        log.info("优惠券核销回退成功 orderNo={}", orderNo);
        return true;
    }
}
