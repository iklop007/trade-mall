package com.trademall.inventory.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存：available(可售) + locked(预扣) = total。
 * 防超卖根本防线：扣减一律走条件更新 WHERE available_stock >= ?
 */
@Data
@TableName("t_stock")
public class Stock {

    @TableId(value = "product_id", type = IdType.INPUT)
    private Long productId;

    private Integer totalStock;

    private Integer availableStock;

    private Integer lockedStock;

    private LocalDateTime updatedAt;
}
