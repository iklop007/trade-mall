package com.trademall.api.trade.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单支付入账结果（跨服务"预期内业务结果"用 DTO 承载，不用异常）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MarkPaidResult implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int OUTCOME_PAID_OK = 1;
    public static final int OUTCOME_ALREADY_PAID = 2;
    public static final int OUTCOME_ORDER_CLOSED = 3;
    public static final int OUTCOME_NOT_FOUND = 4;

    private String orderNo;
    /** 1=入账成功 2=已支付过 3=订单已关闭 4=订单不存在 */
    private Integer outcome;
    private Long userId;
    private BigDecimal payAmount;
}
