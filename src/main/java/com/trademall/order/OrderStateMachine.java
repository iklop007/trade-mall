package com.trademall.order;

import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.order.entity.OrderEvent;
import com.trademall.order.mapper.OrderEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

/**
 * 订单状态机：
 *  - 集中定义合法流转边，非法流转直接拒绝（防御式编程）
 *  - 每次流转记录 t_order_event 流水，支撑审计追踪与售后判定
 *  - 实际状态变更 SQL 一律使用"条件更新"（WHERE status = fromStatus），
 *    以影响行数判断是否并发冲突，状态机 + 行锁 = 双保险
 *
 * 流转图：
 *   WAIT_PAY ──支付成功──> PAID ──发货──> SHIPPED ──签收──> SIGNED ──确认──> COMPLETED
 *      │                     │                │               │
 *      └──超时/取消──> CLOSED ├──申请售后──> REFUNDING <──────┤
 *                              └──退款成功──> REFUNDED
 *   （REFUNDING 被拒绝/关闭可回退 PAID）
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

    /**
     * 校验流转合法性
     */
    public void checkTransition(int fromStatus, int toStatus) {
        Set<Integer> targets = TRANSITIONS.get(fromStatus);
        if (targets == null || !targets.contains(toStatus)) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "订单状态不允许从[" + OrderStatus.desc(fromStatus) + "]流转到[" + OrderStatus.desc(toStatus) + "]");
        }
    }

    /**
     * 记录状态流水（独立事务：状态已成功更新后才记流水，流水失败不影响主流程）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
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
