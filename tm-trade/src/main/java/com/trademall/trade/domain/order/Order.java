package com.trademall.trade.domain.order;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单聚合根（务实 DDD：领域实体即持久化实体）。
 * 状态变更一律通过 OrderMapper 条件更新 SQL（WHERE status = 旧状态），
 * 配合 version 乐观锁，保证并发场景状态机正确性。
 */
@Data
@TableName("t_order")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long userId;

    private BigDecimal totalAmount;

    private BigDecimal discountAmount;

    private BigDecimal payAmount;

    /** 10待支付 20已支付 30已发货 40已签收 50已完成 60已关闭 70退款中 80已退款 */
    private Integer status;

    /** 1普通 2秒杀 */
    private Integer source;

    private Long userCouponId;

    private String receiverName;

    private String receiverPhone;

    private String receiverAddress;

    private String remark;

    private LocalDateTime payTime;

    private LocalDateTime shipTime;

    private LocalDateTime signTime;

    private LocalDateTime completeTime;

    private LocalDateTime closeTime;

    private String closeReason;

    private Integer version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
