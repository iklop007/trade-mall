package com.trademall.api.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 混沌演练开关状态 DTO（管理端聚合展示）
 */
@Data
public class ChaosStatusDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 营销服务故障注入（marketing） */
    private Boolean couponFail;
    /** 支付渠道失败率（payment，0-100） */
    private Integer paymentFailRate;
    /** 支付金额篡改（payment） */
    private Boolean paymentAmountTamper;
    /** 下单测试开关：库存预扣后失败（trade，验证 G1 回滚用） */
    private Boolean tradeCreateFailAfterReserve;
    /** 营销熔断器状态（trade 侧 CircuitBreaker） */
    private String couponBreakerState;
}
