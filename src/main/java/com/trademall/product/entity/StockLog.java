package com.trademall.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存流水：每一次库存变更都有账可查
 */
@Data
@TableName("t_stock_log")
public class StockLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private String orderNo;

    /** 1预扣 2确认扣减 3回补 */
    private Integer changeType;

    private Integer changeQty;

    private Integer availableAfter;

    private String bizDesc;

    private LocalDateTime createdAt;
}
