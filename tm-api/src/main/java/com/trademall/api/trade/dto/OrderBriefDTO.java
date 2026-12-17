package com.trademall.api.trade.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单摘要（支付收银台校验用）
 */
@Data
public class OrderBriefDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String orderNo;
    private Long userId;
    private Integer status;
    private BigDecimal payAmount;
    private Integer source;
}
