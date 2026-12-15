package com.trademall.fulfillment;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.fulfillment.entity.Fulfillment;
import com.trademall.fulfillment.mapper.FulfillmentMapper;
import com.trademall.order.OrderService;
import com.trademall.order.OrderStateMachine;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 履约流转任务：模拟物流签收与交易完成。
 * 生产环境为物流轨迹系统回传签收状态 + 用户确认收货/超时自动确认。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FulfillmentFlowJob {

    private final OrderMapper orderMapper;
    private final OrderService orderService;
    private final OrderStateMachine stateMachine;
    private final FulfillmentMapper fulfillmentMapper;

    @Value("${trade.fulfill.sign-seconds}")
    private long signSeconds;

    @Value("${trade.fulfill.complete-seconds}")
    private long completeSeconds;

    @Scheduled(fixedDelay = 10_000)
    public void flow() {
        signOrders();
        completeOrders();
    }

    /** 已发货超时自动签收 */
    private void signOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(signSeconds);
        List<Order> orders = orderMapper.selectList(new QueryWrapper<Order>()
                .eq("status", OrderStatus.SHIPPED)
                .le("ship_time", deadline)
                .last("LIMIT 50"));
        for (Order order : orders) {
            if (orderService.markOrderSigned(order) == 0) {
                continue;
            }
            stateMachine.recordEvent(order.getOrderNo(), OrderStatus.SHIPPED, OrderStatus.SIGNED,
                    OrderStateMachine.EVENT_SIGN, "物流签收");
            fulfillmentMapper.markSigned(order.getOrderNo());
        }
    }

    /** 已签收超时自动确认完成 */
    private void completeOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(completeSeconds);
        List<Order> orders = orderMapper.selectList(new QueryWrapper<Order>()
                .eq("status", OrderStatus.SIGNED)
                .le("sign_time", deadline)
                .last("LIMIT 50"));
        for (Order order : orders) {
            if (orderService.markOrderCompleted(order) == 0) {
                continue;
            }
            stateMachine.recordEvent(order.getOrderNo(), OrderStatus.SIGNED, OrderStatus.COMPLETED,
                    OrderStateMachine.EVENT_COMPLETE, "超时自动确认收货");
        }
    }
}
