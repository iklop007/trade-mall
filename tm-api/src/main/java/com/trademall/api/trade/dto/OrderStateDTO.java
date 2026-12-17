package com.trademall.api.trade.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单状态摘要（库存对账/支付校验跨服务查询用）
 */
@Data
public class OrderStateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String orderNo;
    private Long userId;
    private Integer status;
    private BigDecimal payAmount;
    private LocalDateTime closeTime;
}
