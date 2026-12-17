package com.trademall.trade.application.tx;

/**
 * 重复下单信号（幂等表唯一索引冲突）：触发 G1 全局回滚（TCC cancel 自动执行），
 * 由 OrderAppService 捕获后查幂等表返回首次订单号。
 */
public class DuplicateOrderSignal extends RuntimeException {

    public DuplicateOrderSignal() {
        super("重复提交");
    }
}
