package com.trademall.api.payment.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付单 DTO（字段与旧 Payment 实体对齐，新增 refundNo）
 */
@Data
public class PaymentDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String payNo;
    private String orderNo;
    private Long userId;
    private Integer channel;
    private BigDecimal payAmount;
    private Integer status;
    private String channelTradeNo;
    private LocalDateTime payTime;
    private LocalDateTime refundTime;
    private String refundNo;
}
