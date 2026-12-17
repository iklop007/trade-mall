package com.trademall.api.trade.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 运营总览（trade 聚合本域 + payment/marketing Ops RPC）
 */
@Data
public class AdminOverviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 今日订单数 */
    private Long todayOrders;
    /** 待支付订单数 */
    private Long waitPayOrders;
    /** 今日支付金额（payment 域） */
    private BigDecimal todayPayAmount;
    /** 待审核退款数 */
    private Long pendingRefunds;
    /** 未处理对账差异数（payment 域） */
    private Long openDiffs;
    /** 死信消息数（三域聚合） */
    private Long deadMessages;
    /** 待处理券数（marketing 域） */
    private Long couponPending;
}
