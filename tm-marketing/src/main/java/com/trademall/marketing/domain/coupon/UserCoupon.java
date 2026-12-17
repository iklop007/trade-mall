package com.trademall.marketing.domain.coupon;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户券状态机：1未使用 2已锁定(下单) 3已使用(支付成功) 4已过期。
 * 所有状态变更均为条件更新，同一张券不会被两个订单并发锁定/使用。
 */
@Data
@TableName("t_user_coupon")
public class UserCoupon {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long couponId;

    private Integer status;

    private String orderNo;

    private LocalDateTime lockTime;

    private LocalDateTime usedTime;

    private LocalDateTime expireTime;

    private LocalDateTime createdAt;
}
