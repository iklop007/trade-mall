package com.trademall.payment.application.tx;

import com.trademall.api.trade.dto.MarkPaidResult;

/**
 * 订单已关闭信号（支付与关单并发时由 G2 抛出）：
 * 触发 G2 全局回滚（回调日志/支付单 1→2 被 undo、库存确认与券核销 TCC cancel），
 * 随后由编排层转入 G2b 自动退款（资损兜底）。
 */
public class OrderClosedSignal extends RuntimeException {

    private final MarkPaidResult result;

    public OrderClosedSignal(MarkPaidResult result) {
        super("支付成功但订单已关闭");
        this.result = result;
    }

    public MarkPaidResult getResult() {
        return result;
    }
}
