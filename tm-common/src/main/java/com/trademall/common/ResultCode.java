package com.trademall.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一响应码
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(0, "成功"),
    PARAM_ERROR(400, "参数错误"),
    RATE_LIMIT(429, "系统繁忙，请稍后再试"),

    BIZ_ERROR(1000, "业务处理失败"),
    STOCK_NOT_ENOUGH(1001, "库存不足"),
    ORDER_STATUS_ERROR(1002, "订单状态不允许该操作"),
    COUPON_ERROR(1003, "优惠券不可用"),
    SECKILL_SOLD_OUT(1004, "已售罄"),
    SECKILL_DUPLICATE(1005, "请勿重复抢购"),
    PAY_ERROR(1006, "支付处理失败"),
    REFUND_ERROR(1007, "退款处理失败"),
    DUPLICATE_SUBMIT(1008, "请勿重复提交"),

    SYSTEM_ERROR(5000, "系统开小差了，请稍后再试");

    private final int code;
    private final String message;
}
