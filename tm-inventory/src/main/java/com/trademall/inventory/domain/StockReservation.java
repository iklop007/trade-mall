package com.trademall.inventory.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存预占台账 —— TCC 业务资源句柄，跨全局事务衔接的唯一事实。
 *
 * 状态机（所有迁移均为条件更新，影响行数裁决）：
 *   1 RESERVED ──G2 stockConfirm.try──▶ 2 CONFIRMED ──G3 stockRestock.try──▶ 5 RESTOCKED
 *      │   ▲                                  │  ▲                                  │
 * G1 cancel│   │G2 confirm.cancel              │  │G3 restock.cancel                 │
 *      ▼   │                                  ▼  │                                  ▼
 *   4 CANCELLED                            (2◀─┘)                               (5→2)
 *      │
 * ORDER_CLOSED 消费（仅 status=1 迁移）
 *      ▼
 *   3 RELEASED
 */
@Data
@TableName("t_stock_reservation")
public class StockReservation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单号（跨全局事务业务键，与商品号构成唯一键） */
    private String orderNo;

    private Long productId;

    private Integer quantity;

    /** 1=RESERVED 2=CONFIRMED 3=RELEASED 4=CANCELLED 5=RESTOCKED */
    private Integer status;

    private String bizDesc;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
