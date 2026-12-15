package com.trademall.payment;

import com.trademall.common.Constants;
import com.trademall.order.OrderService;
import com.trademall.order.OrderStateMachine;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.order.entity.OrderItem;
import com.trademall.order.mapper.OrderItemMapper;
import com.trademall.coupon.mapper.UserCouponMapper;
import com.trademall.outbox.OutboxPublisher;
import com.trademall.payment.entity.Payment;
import com.trademall.payment.entity.PaymentCallbackLog;
import com.trademall.payment.mapper.PaymentCallbackLogMapper;
import com.trademall.payment.mapper.PaymentMapper;
import com.trademall.refund.entity.Refund;
import com.trademall.refund.mapper.RefundMapper;
import com.trademall.stock.StockService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 支付回调处理 —— 交易域资金安全核心。
 *
 * 幂等三道防线：
 *   1. 回调日志唯一索引 (channel, channel_trade_no)：重复回调直接返回成功应答
 *   2. 支付流水条件更新（status 1->2）：重复入账被状态机拦截
 *   3. 订单条件更新（status 10->20）：支付与关单并发时以影响行数裁决
 *
 * 资损防控：
 *   - 回调金额必须与应付金额一致，不一致拒绝入账并告警（渠道会重试，重试仍拒）
 *   - "支付成功但订单已关闭"场景：自动退款 + 告警（关单与支付并发的兜底处理）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentCallbackService {

    private final PaymentMapper paymentMapper;
    private final PaymentCallbackLogMapper callbackLogMapper;
    private final OrderService orderService;
    private final OrderStateMachine stateMachine;
    private final OrderItemMapper orderItemMapper;
    private final UserCouponMapper userCouponMapper;
    private final StockService stockService;
    private final OutboxPublisher outboxPublisher;
    private final RefundMapper refundMapper;

    /**
     * 处理渠道支付成功回调。
     * @return "success" 应答渠道成功（含重复回调）；"fail" 拒绝入账（金额不一致等）
     */
    @Transactional
    public String handleCallback(String payNo, String channelTradeNo, BigDecimal callbackAmount, String notifyBody) {
        Payment payment = paymentMapper.selectOne(
                new QueryWrapper<Payment>().eq("pay_no", payNo));
        if (payment == null) {
            log.error("回调对应支付单不存在 payNo={}", payNo);
            return "fail";
        }
        // 防线1：回调去重（唯一索引兜底，重复回调直接成功应答，渠道停止重试）
        try {
            PaymentCallbackLog logRow = new PaymentCallbackLog();
            logRow.setPayNo(payNo);
            logRow.setChannel(payment.getChannel());
            logRow.setChannelTradeNo(channelTradeNo);
            logRow.setNotifyBody(notifyBody);
            logRow.setResult(1);
            callbackLogMapper.insert(logRow);
        } catch (DuplicateKeyException e) {
            log.info("重复回调，幂等拦截 payNo={} channelTradeNo={}", payNo, channelTradeNo);
            return "success";
        }
        // 资损防控：金额校验，不一致拒绝入账
        if (callbackAmount == null || callbackAmount.compareTo(payment.getPayAmount()) != 0) {
            log.error("【资损告警】回调金额与应付金额不一致，拒绝入账 payNo={} 应付={} 回调={}",
                    payNo, payment.getPayAmount(), callbackAmount);
            markCallbackRejected(payNo, channelTradeNo);
            return "fail";
        }
        // 防线2：支付流水 1->2 条件更新
        int payRows = paymentMapper.markSuccess(payNo, channelTradeNo);
        if (payRows == 0) {
            // 已成功（重复处理）或已退款等：不再重复推进
            return "success";
        }
        // 防线3：订单 10->20 条件更新
        Order order = orderService.getByOrderNo(payment.getOrderNo());
        if (order == null) {
            log.error("支付单关联订单不存在 payNo={} orderNo={}", payNo, payment.getOrderNo());
            return "fail";
        }
        int orderRows = orderService.markOrderPaid(order);
        if (orderRows == 0) {
            // 影响行数为 0：重新读取最新状态裁决（避免脏读误判）
            Order fresh = orderService.getByOrderNo(order.getOrderNo());
            if (fresh != null && fresh.getStatus() == OrderStatus.CLOSED) {
                // 关单与支付并发：钱已收、单已关 -> 自动退款 + 告警（资损兜底）
                log.error("【资损告警】支付成功但订单已关闭，自动退款 orderNo={} payNo={}",
                        order.getOrderNo(), payNo);
                autoRefundClosedOrder(payment, order);
            }
            return "success";
        }
        stateMachine.recordEvent(order.getOrderNo(), OrderStatus.WAIT_PAY, OrderStatus.PAID,
                OrderStateMachine.EVENT_PAY, "支付成功（渠道回调）");
        // 优惠券核销
        if (order.getUserCouponId() != null) {
            userCouponMapper.useCoupon(order.getUserCouponId(), order.getOrderNo());
        }
        // 库存确认扣减（locked -> 已售）
        List<OrderItem> items = orderItemMapper.selectList(
                new QueryWrapper<OrderItem>().eq("order_no", order.getOrderNo()));
        for (OrderItem item : items) {
            stockService.confirmDeduct(item.getProductId(), item.getQuantity(), order.getOrderNo());
        }
        // 本地消息表：通知履约发货（与支付结果同事务提交）
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderNo", order.getOrderNo());
        payload.put("userId", order.getUserId());
        outboxPublisher.publish(Constants.OutboxTopic.PAY_SUCCESS, order.getOrderNo(), payload);
        log.info("支付入账成功 payNo={} orderNo={} amount={}", payNo, order.getOrderNo(), payment.getPayAmount());
        return "success";
    }

    private void markCallbackRejected(String payNo, String channelTradeNo) {
        callbackLogMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<PaymentCallbackLog>()
                .eq("pay_no", payNo)
                .eq("channel_trade_no", channelTradeNo)
                .set("result", 0));
    }

    /** 支付成功但订单已关闭：自动退款（生产为退款接口 + 人工复核） */
    private void autoRefundClosedOrder(Payment payment, Order order) {
        paymentMapper.markRefunded(payment.getPayNo());
        Refund refund = new Refund();
        refund.setRefundNo(IdWorker.getIdStr());
        refund.setOrderNo(order.getOrderNo());
        refund.setUserId(order.getUserId());
        refund.setRefundAmount(payment.getPayAmount());
        refund.setReason("支付成功但订单已关闭，系统自动退款");
        refund.setStatus(Constants.RefundStatus.SUCCESS);
        refund.setAuditRemark("自动退款（关单与支付并发兜底）");
        refund.setRefundTime(LocalDateTime.now());
        refundMapper.insert(refund);
    }
}
