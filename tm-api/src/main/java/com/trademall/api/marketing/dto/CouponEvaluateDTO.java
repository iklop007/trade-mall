package com.trademall.api.marketing.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 券可用性评估结果（只读）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CouponEvaluateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userCouponId;
    private BigDecimal discountAmount;

    public static CouponEvaluateDTO none() {
        return new CouponEvaluateDTO(null, BigDecimal.ZERO);
    }
}
