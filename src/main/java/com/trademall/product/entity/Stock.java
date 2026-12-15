package com.trademall.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存：available(可售) + locked(预扣) = total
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
