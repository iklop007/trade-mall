package com.trademall.marketing.domain.coupon;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_coupon")
public class Coupon {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 1满减 */
    private Integer type;

    /** 使用门槛 */
    private BigDecimal thresholdAmount;

    /** 优惠金额 */
    private BigDecimal discountAmount;

    /** 发放总量 */
    private Integer totalQty;

    /** 已发放 */
    private Integer issuedQty;

    private Integer perUserLimit;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 1启用 0停用 */
    private Integer status;

    private LocalDateTime createdAt;
}
