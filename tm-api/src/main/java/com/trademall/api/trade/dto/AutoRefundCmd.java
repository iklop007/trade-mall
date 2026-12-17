package com.trademall.api.trade.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 自动退款指令（G2b：支付成功但订单已关闭 → 交易域插成功态退款单）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AutoRefundCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private String orderNo;
    private String payNo;
    private String refundNo;
    private BigDecimal amount;
    private String reason;
}
