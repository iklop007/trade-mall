package com.trademall.marketing.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.marketing.dto.CouponEvaluateDTO;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.marketing.domain.coupon.Coupon;
import com.trademall.marketing.domain.coupon.UserCoupon;
import com.trademall.marketing.infrastructure.persistence.mapper.CouponMapper;
import com.trademall.marketing.infrastructure.persistence.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 优惠券应用服务：领取/查询/只读评估。
 * 发券防超发：issued_qty < total_qty 条件更新；领券防重复：唯一索引 (user_id, coupon_id)。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponAppService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    public static class CouponVO {
        public Long couponId;
        public Long userCouponId;
        public String name;
        public BigDecimal thresholdAmount;
        public BigDecimal discountAmount;
        public Integer status;
        public LocalDateTime expireTime;
        public String orderNo;
    }

    /** 可领取的券列表 */
    public List<Coupon> listAvailable() {
        return couponMapper.selectList(new QueryWrapper<Coupon>()
                .eq("status", 1)
                .le("start_time", LocalDateTime.now())
                .ge("end_time", LocalDateTime.now())
                .orderByDesc("discount_amount"));
    }

    /** 我的券 */
    public List<CouponVO> myCoupons(Long userId, Integer status) {
        QueryWrapper<UserCoupon> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (status != null) {
            qw.eq("status", status);
        }
        List<UserCoupon> userCoupons = userCouponMapper.selectList(qw);
        if (userCoupons.isEmpty()) {
            return List.of();
        }
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(
                        userCoupons.stream().map(UserCoupon::getCouponId).toList())
                .stream().collect(Collectors.toMap(Coupon::getId, Function.identity()));
        return userCoupons.stream().map(uc -> {
            Coupon c = couponMap.get(uc.getCouponId());
            CouponVO vo = new CouponVO();
            vo.couponId = uc.getCouponId();
            vo.userCouponId = uc.getId();
            vo.name = c == null ? "" : c.getName();
            vo.thresholdAmount = c == null ? BigDecimal.ZERO : c.getThresholdAmount();
            vo.discountAmount = c == null ? BigDecimal.ZERO : c.getDiscountAmount();
            vo.status = uc.getStatus();
            vo.expireTime = uc.getExpireTime();
            vo.orderNo = uc.getOrderNo();
            return vo;
        }).toList();
    }

    /** 领券 */
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long userId, Long couponId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() != 1) {
            throw new BizException(ResultCode.COUPON_ERROR, "优惠券不存在或已停用");
        }
        if (LocalDateTime.now().isAfter(coupon.getEndTime())) {
            throw new BizException(ResultCode.COUPON_ERROR, "活动已结束");
        }
        // 防超发：issued_qty < total_qty 条件更新
        int rows = couponMapper.incrIssued(couponId);
        if (rows == 0) {
            throw new BizException(ResultCode.COUPON_ERROR, "来晚啦，券已被抢光");
        }
        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(Constants.UserCouponStatus.UNUSED);
        uc.setExpireTime(coupon.getEndTime());
        try {
            userCouponMapper.insert(uc);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.COUPON_ERROR, "您已领取过该优惠券");
        }
    }

    /**
     * 只读评估（下单前调用）：券可用性校验 + 返回优惠金额，不修改数据。
     * 业务拒绝抛 BizException（下单链路原样上抛）；锁券走 CouponLockTccAction。
     */
    public CouponEvaluateDTO evaluate(Long userCouponId, Long userId, BigDecimal orderTotal) {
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
        return new CouponEvaluateDTO(userCouponId, coupon.getDiscountAmount());
    }
}
