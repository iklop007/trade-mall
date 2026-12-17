package com.trademall.trade.domain.order;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单状态流水（事件溯源，支撑审计追踪与售后判定）
 */
@Data
@TableName("t_order_event")
public class OrderEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Integer fromStatus;

    private Integer toStatus;

    private String eventType;

    private String remark;

    private LocalDateTime createdAt;
}
