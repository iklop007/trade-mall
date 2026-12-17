package com.trademall.trade.infrastructure.chaos;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 混沌演练开关（交易域，进程内内存状态）：
 * createFailAfterReserve=true 时 G1 在库存预扣 TCC 分支之后抛异常，
 * 用于验证全局事务回滚（观察 stockReserve.cancel / 台账 / fence 的完整回滚链路）。
 */
@Component
public class TradeChaosState {

    private final AtomicBoolean createFailAfterReserve = new AtomicBoolean(false);

    public boolean isCreateFailAfterReserve() {
        return createFailAfterReserve.get();
    }

    public void setCreateFailAfterReserve(boolean fail) {
        createFailAfterReserve.set(fail);
    }

    public void reset() {
        createFailAfterReserve.set(false);
    }
}
