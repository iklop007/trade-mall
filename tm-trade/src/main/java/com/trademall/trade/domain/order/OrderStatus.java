package com.trademall.trade.domain.order;

/**
 * 订单状态码值。
 * 状态机流转见 {@link OrderStateMachine}，所有状态变更必须通过
 * "条件更新 + 状态流水"完成，保证并发下的流转正确性与可审计性。
 */
public final class OrderStatus {

    /** 待支付 */
    public static final int WAIT_PAY = 10;
    /** 已支付（待发货） */
    public static final int PAID = 20;
    /** 已发货（运输中） */
    public static final int SHIPPED = 30;
    /** 已签收（待确认） */
    public static final int SIGNED = 40;
    /** 已完成（交易成功） */
    public static final int COMPLETED = 50;
    /** 已关闭（超时未支付/用户取消） */
    public static final int CLOSED = 60;
    /** 退款中 */
    public static final int REFUNDING = 70;
    /** 已退款（终态） */
    public static final int REFUNDED = 80;

    private OrderStatus() {
    }

    public static String desc(int status) {
        return switch (status) {
            case WAIT_PAY -> "待支付";
            case PAID -> "待发货";
            case SHIPPED -> "运输中";
            case SIGNED -> "待确认";
            case COMPLETED -> "交易成功";
            case CLOSED -> "交易关闭";
            case REFUNDING -> "退款中";
            case REFUNDED -> "已退款";
            default -> "未知状态";
        };
    }
}
