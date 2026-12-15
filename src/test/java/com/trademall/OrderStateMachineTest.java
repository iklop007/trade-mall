package com.trademall;

import com.trademall.common.BizException;
import com.trademall.order.OrderStateMachine;
import com.trademall.order.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 订单状态机单元测试：合法流转放行、非法流转拒绝
 */
class OrderStateMachineTest {

    private final OrderStateMachine stateMachine = new OrderStateMachine(null);

    @Test
    void testLegalTransitions() {
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.WAIT_PAY, OrderStatus.PAID));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.WAIT_PAY, OrderStatus.CLOSED));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.PAID, OrderStatus.SHIPPED));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.PAID, OrderStatus.REFUNDING));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.SHIPPED, OrderStatus.SIGNED));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.SHIPPED, OrderStatus.REFUNDING));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.SIGNED, OrderStatus.COMPLETED));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.REFUNDING, OrderStatus.REFUNDED));
        assertDoesNotThrow(() -> stateMachine.checkTransition(OrderStatus.REFUNDING, OrderStatus.PAID));
    }

    @Test
    void testIllegalTransitions() {
        // 待支付不能直接发货/签收/完成
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.WAIT_PAY, OrderStatus.SHIPPED));
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.WAIT_PAY, OrderStatus.SIGNED));
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.WAIT_PAY, OrderStatus.COMPLETED));
        // 终态不可再流转
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.CLOSED, OrderStatus.PAID));
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.COMPLETED, OrderStatus.REFUNDING));
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.REFUNDED, OrderStatus.COMPLETED));
        // 已支付不能跳回待支付
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.PAID, OrderStatus.WAIT_PAY));
        // 已签收不能直接关闭
        assertThrows(BizException.class, () -> stateMachine.checkTransition(OrderStatus.SIGNED, OrderStatus.CLOSED));
    }
}
