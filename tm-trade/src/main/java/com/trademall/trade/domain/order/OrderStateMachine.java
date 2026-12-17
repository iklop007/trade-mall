package com.trademall.trade.domain.order;

import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.trade.infrastructure.persistence.mapper.OrderEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * 订单状态机：
 *  - 集中定义合法流转边，非法流转直接拒绝（防御式编程）
 *  - 每次流转记录 t_order_event 流水，支撑审计追踪与售后判定
 *  - 实际状态变更 SQL 一律使用"条件更新"（WHERE status = fromStatus），
 *    以影响行数判断是否并发冲突，状态机 + 行锁 = 双保险
 *
 * 微服务改造修复：recordEvent 不再使用 REQUIRES_NEW ——
 * 事件流水与业务写在同一本地事务（AT 分支）内提交或回滚，
 * 杜绝"外层事务回滚后流水残留"的脏数据。
 */
@Component
@RequiredArgsConstructor
public class OrderStateMachine {

    public static final String EVENT_CREATE = "CREATE";
    public static final String EVENT_PAY = "PAY";
    public static final String EVENT_SHIP = "SHIP";
    public static final String EVENT_SIGN = "SIGN";
    public static final String EVENT_COMPLETE = "COMPLETE";
    public static final String EVENT_CLOSE = "CLOSE";
    public static final String EVENT_APPLY_REFUND = "APPLY_REFUND";
    public static final String EVENT_REFUND_SUCCESS = "REFUND_SUCCESS";
    public static final String EVENT_REFUND_REJECT = "REFUND_REJECT";

    /** 合法流转表：fromStatus -> 允许的 toStatus */
    private static final Map<Integer, Set<Integer>> TRANSITIONS = Map.of(
            OrderStatus.WAIT_PAY, Set.of(OrderStatus.PAID, OrderStatus.CLOSED),
            OrderStatus.PAID, Set.of(OrderStatus.SHIPPED, OrderStatus.REFUNDING),
            OrderStatus.SHIPPED, Set.of(OrderStatus.SIGNED, OrderStatus.REFUNDING),
            OrderStatus.SIGNED, Set.of(OrderStatus.COMPLETED, OrderStatus.REFUNDING),
            OrderStatus.REFUNDING, Set.of(OrderStatus.REFUNDED, OrderStatus.PAID)
    );

    private final OrderEventMapper orderEventMapper;

    /** 校验流转合法性 */
    public void checkTransition(int fromStatus, int toStatus) {
        Set<Integer> targets = TRANSITIONS.get(fromStatus);
        if (targets == null || !targets.contains(toStatus)) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "订单状态不允许从[" + OrderStatus.desc(fromStatus) + "]流转到[" + OrderStatus.desc(toStatus) + "]");
        }
    }

    /** 记录状态流水：与调用方业务写同一本地事务（调用方须在事务内调用） */
    public void recordEvent(String orderNo, int fromStatus, int toStatus, String eventType, String remark) {
        OrderEvent event = new OrderEvent();
        event.setOrderNo(orderNo);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setEventType(eventType);
        event.setRemark(remark);
        orderEventMapper.insert(event);
    }
}
