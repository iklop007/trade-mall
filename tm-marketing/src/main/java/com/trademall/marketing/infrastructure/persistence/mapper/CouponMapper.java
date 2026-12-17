package com.trademall.marketing.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.marketing.domain.coupon.Coupon;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface CouponMapper extends BaseMapper<Coupon> {

    /** 发券计数：issued_qty < total_qty 条件更新，防超发 */
    @Update("UPDATE t_coupon SET issued_qty = issued_qty + 1 " +
            "WHERE id = #{couponId} AND issued_qty < total_qty")
    int incrIssued(@Param("couponId") Long couponId);
}
