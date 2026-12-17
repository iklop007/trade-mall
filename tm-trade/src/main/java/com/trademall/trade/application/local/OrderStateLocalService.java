package com.trademall.trade.application.local;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.trade.dto.MarkPaidResult;
import com.trademall.common.Constants;
import com.trademall.common.mq.outbox.OutboxPublisher;
import com.trademall.trade.domain.order.Order;
import com.trademall.trade.domain.order.OrderItem;
import com.trademall.trade.domain.order.OrderStateMachine;
import com.trademall.trade.domain.order.OrderStatus;
import com.trademall.trade.infrastructure.persistence.mapper.OrderItemMapper;
import com.trademall.trade.infrastructure.persistence.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单状态本地服务：状态条件更新 + 事件流水 + 关单消息发布，全部同一本地事务。
 * 修复旧隐患：closeOrder 三写（markClosed + recordEvent + outbox）现在原子提交；
 * G2 内 markOrderPaid 经 Dubbo 调用时为 AT 分支（全局回滚自动 undo）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStateLocalService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStateMachine stateMachine;
    private final OutboxPublisher outboxPublisher;

    public Order getByOrderNo(String orderNo) {
        return orderMapper.selectOne(new QueryWrapper<Order>().eq("order_no", orderNo));
    }

    /**
     * 关闭订单（10→60）：条件更新 + 流水 + ORDER_CLOSED 消息，同一本地事务。
     * 消息投递失败随事务回滚，杜绝"关了单没消息"或"有消息单没关"。
     */
    @Transactional(rollbackFor = Exception.class)
    public void closeOrder(Order order, String reason) {
        int rows = orderMapper.markClosed(order.getOrderNo(), order.getVersion(), reason);
        if (rows == 0) {
            throw new com.trademall.common.BizException(com.trademall.common.ResultCode.ORDER_STATUS_ERROR,
                    "订单状态已变化，请刷新后重试");
        }
        stateMachine.recordEvent(order.getOrderNo(), OrderStatus.WAIT_PAY, OrderStatus.CLOSED,
                OrderStateMachine.EVENT_CLOSE, reason);
        publishOrderClosed(order, reason);
        log.info("订单关闭 orderNo={} reason={}", order.getOrderNo(), reason);
    }

    /** 发布"订单关闭"消息：库存回补 + 券释放（RocketMQ 最终一致） */
    private void publishOrderClosed(Order order, String reason) {
        List<OrderItem> orderItems = orderItemMapper.selectList(
                new QueryWrapper<OrderItem>().eq("order_no", order.getOrderNo()));
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderNo", order.getOrderNo());
        payload.put("userCouponId", order.getUserCouponId());
        payload.put("reason", reason);
        payload.put("items", orderItems.stream()
                .map(i -> Map.of("productId", i.getProductId(), "quantity", i.getQuantity()))
                .toList());
        outboxPublisher.publish(Constants.MqTopics.ORDER_CLOSED, order.getOrderNo(), payload);
    }

    /**
     * 订单支付入账（10→20，G2 内 AT 分支）：
     * 条件更新以影响行数裁决与关单的并发竞争，返回结果由支付域决策。
     */
    @Transactional(rollbackFor = Exception.class)
    public MarkPaidResult markOrderPaid(String orderNo, String payNo) {
        Order order = getByOrderNo(orderNo);
        if (order == null) {
            return new MarkPaidResult(orderNo, MarkPaidResult.OUTCOME_NOT_FOUND, null, null);
        }
        if (order.getStatus() == OrderStatus.WAIT_PAY) {
            int rows = orderMapper.markPaid(orderNo, order.getVersion());
            if (rows == 0) {
                // 并发竞争失败：重读最新状态裁决（避免脏读误判）
                Order fresh = getByOrderNo(orderNo);
                if (fresh != null && fresh.getStatus() == OrderStatus.CLOSED) {
                    return new MarkPaidResult(orderNo, MarkPaidResult.OUTCOME_ORDER_CLOSED,
                            fresh.getUserId(), fresh.getPayAmount());
                }
                return new MarkPaidResult(orderNo, MarkPaidResult.OUTCOME_ALREADY_PAID,
                        fresh == null ? null : fresh.getUserId(), fresh == null ? null : fresh.getPayAmount());
            }
            stateMachine.recordEvent(orderNo, OrderStatus.WAIT_PAY, OrderStatus.PAID,
                    OrderStateMachine.EVENT_PAY, "支付成功（渠道回调）");
            return new MarkPaidResult(orderNo, MarkPaidResult.OUTCOME_PAID_OK,
                    order.getUserId(), order.getPayAmount());
        }
        if (order.getStatus() == OrderStatus.CLOSED) {
            return new MarkPaidResult(orderNo, MarkPaidResult.OUTCOME_ORDER_CLOSED,
                    order.getUserId(), order.getPayAmount());
        }
        return new MarkPaidResult(orderNo, MarkPaidResult.OUTCOME_ALREADY_PAID,
                order.getUserId(), order.getPayAmount());
    }

    /** 发货（20→30，PAY_SUCCESS 消费） */
    @Transactional(rollbackFor = Exception.class)
    public int markOrderShipped(String orderNo) {
        Order order = getByOrderNo(orderNo);
        if (order == null) {
            return 0;
        }
        int rows = orderMapper.markShipped(orderNo, order.getVersion());
        if (rows > 0) {
            stateMachine.recordEvent(orderNo, OrderStatus.PAID, OrderStatus.SHIPPED,
                    OrderStateMachine.EVENT_SHIP, "仓库发货");
        }
        return rows;
    }

    /** 签收（30→40，履约任务） */
    @Transactional(rollbackFor = Exception.class)
    public int markOrderSigned(String orderNo) {
        Order order = getByOrderNo(orderNo);
        if (order == null) {
            return 0;
        }
        int rows = orderMapper.markSigned(orderNo, order.getVersion());
        if (rows > 0) {
            stateMachine.recordEvent(orderNo, OrderStatus.SHIPPED, OrderStatus.SIGNED,
                    OrderStateMachine.EVENT_SIGN, "物流签收");
        }
        return rows;
    }

    /** 完成（40→50，履约任务） */
    @Transactional(rollbackFor = Exception.class)
    public int markOrderCompleted(String orderNo) {
        Order order = getByOrderNo(orderNo);
        if (order == null) {
            return 0;
        }
        int rows = orderMapper.markCompleted(orderNo, order.getVersion());
        if (rows > 0) {
            stateMachine.recordEvent(orderNo, OrderStatus.SIGNED, OrderStatus.COMPLETED,
                    OrderStateMachine.EVENT_COMPLETE, "超时自动确认收货");
        }
        return rows;
    }

    /** 超时待支付订单扫描（关单任务） */
    public List<Order> listTimeoutWaitPay(LocalDateTime deadline, int limit) {
        return orderMapper.selectList(new QueryWrapper<Order>()
                .eq("status", OrderStatus.WAIT_PAY)
                .le("created_at", deadline)
                .orderByAsc("created_at")
                .last("LIMIT " + limit));
    }

    /** 订单分页查询（userId 为 null 时不过滤用户，供关单扫描等内部使用） */
    public com.baomidou.mybatisplus.extension.plugins.pagination.Page<Order> pageByUser(
            Long userId, Integer status, int page, int size) {
        QueryWrapper<Order> qw = new QueryWrapper<>();
        if (userId != null) {
            qw.eq("user_id", userId);
        }
        if (status != null) {
            qw.eq("status", status);
        }
        qw.orderByDesc("created_at");
        return orderMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size), qw);
    }
}
