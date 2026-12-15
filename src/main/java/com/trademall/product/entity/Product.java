package com.trademall.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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

    /** 可售库存（非表字段，查询时填充） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer availableStock;

    /** 秒杀价（非表字段，秒杀频道查询时填充） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private java.math.BigDecimal seckillPrice;
}
