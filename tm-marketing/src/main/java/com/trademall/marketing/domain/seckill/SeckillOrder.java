package com.trademall.marketing.domain.seckill;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 秒杀下单记录：唯一索引 (activity_id, user_id) 保证一人一单。
 * order_no 由交易域建单成功后的 bindOrder 回填。
 */
@Data
@TableName("t_seckill_order")
public class SeckillOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long userId;

    private String orderNo;

    private LocalDateTime createdAt;
}
