package com.trademall.product.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体（务实 DDD：领域实体即持久化实体）
 */
@Data
@TableName("t_product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String subtitle;

    private Long categoryId;

    /** 售价：金额一律 BigDecimal，禁止浮点 */
    private BigDecimal price;

    /** 划线价 */
    private BigDecimal originalPrice;

    private String mainImage;

    private String detail;

    /** 累计销量 */
    private Integer sales;

    /** 1上架 0下架 */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 可售库存（非表字段，查询时经库存中心 RPC 批量填充） */
    @TableField(exist = false)
    private Integer availableStock;
}
