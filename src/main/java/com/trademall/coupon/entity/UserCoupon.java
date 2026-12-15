package com.trademall.coupon.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户券：1未使用 2已锁定(下单) 3已使用(支付成功) 4已过期
 * 唯一索引 (user_id, coupon_id) 兜底防重复领取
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
