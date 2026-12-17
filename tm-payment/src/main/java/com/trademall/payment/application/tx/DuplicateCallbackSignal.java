package com.trademall.payment.application.tx;

/**
 * 重复回调信号：回调日志唯一索引冲突或支付单 1→2 条件更新 0 行。
 * G2 回滚（无实际写入需回滚）后按成功应答渠道。
 */
public class DuplicateCallbackSignal extends RuntimeException {

    public DuplicateCallbackSignal() {
        super("重复回调");
    }
}
