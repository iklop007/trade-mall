package com.trademall.marketing.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.marketing.domain.coupon.UserCoupon;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 用户券 Mapper：所有状态变更均为条件更新，保证同一张券不会被并发锁定/使用。
 */
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    /** TCC try：锁定券 未使用(1) -> 已锁定(2) */
    @Update("UPDATE t_user_coupon SET status = 2, lock_time = NOW(), order_no = #{orderNo} " +
            "WHERE id = #{id} AND user_id = #{userId} AND status = 1")
    int lockCoupon(@Param("id") Long id, @Param("userId") Long userId, @Param("orderNo") String orderNo);

    /** TCC cancel：释放券 已锁定(2) -> 未使用(1)（按订单号，防串单） */
    @Update("UPDATE t_user_coupon SET status = 1, order_no = '', lock_time = NULL " +
            "WHERE id = #{id} AND order_no = #{orderNo} AND status = 2")
    int releaseCoupon(@Param("id") Long id, @Param("orderNo") String orderNo);

    /** TCC try：核销券 已锁定(2) -> 已使用(3)（按订单号） */
    @Update("UPDATE t_user_coupon SET status = 3, used_time = NOW() " +
            "WHERE order_no = #{orderNo} AND status = 2")
    int useCouponByOrderNo(@Param("orderNo") String orderNo);

    /** TCC cancel：核销回退 已使用(3) -> 已锁定(2)（按订单号） */
    @Update("UPDATE t_user_coupon SET status = 2, used_time = NULL " +
            "WHERE order_no = #{orderNo} AND status = 3")
    int revertUseByOrderNo(@Param("orderNo") String orderNo);

    /** 关单释放（ORDER_CLOSED 消费）：已锁定(2) -> 未使用(1)（按订单号） */
    @Update("UPDATE t_user_coupon SET status = 1, order_no = '', lock_time = NULL " +
            "WHERE order_no = #{orderNo} AND status = 2")
    int releaseByOrderNo(@Param("orderNo") String orderNo);

    /** 批量过期：未使用且超过有效期 -> 已过期(4) */
    @Update("UPDATE t_user_coupon SET status = 4 WHERE status = 1 AND expire_time < NOW()")
    int expireByTime();
}
