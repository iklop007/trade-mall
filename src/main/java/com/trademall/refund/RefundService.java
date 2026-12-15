package com.trademall.refund;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.fulfillment.entity.Fulfillment;
import com.trademall.fulfillment.mapper.FulfillmentMapper;
import com.trademall.order.OrderService;
import com.trademall.order.OrderStateMachine;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.order.entity.OrderItem;
import com.trademall.order.mapper.OrderItemMapper;
import com.trademall.payment.entity.Payment;
import com.trademall.payment.mapper.PaymentMapper;
import com.trademall.refund.entity.Refund;
import com.trademall.refund.mapper.RefundMapper;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 售后域：退款申请 -> 审核 -> 退款执行 -> 库存回补。
 *
 * 关键设计：
 *   - 申请即把订单置为"退款中"（70），阻断发货/重复申请等并发操作
 *   - 退款执行：支付流水 2->4、售后单 2->4、订单 70->80 全部条件更新，任一失败整体回滚
 *   - 库存回补：未发货订单回补 locked（预扣仍在）；已发货订单直接增加 available
 *   - 审核拒绝后订单回退"已支付"（70->20），可重新申请
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundMapper refundMapper;
    private final OrderService orderService;
    private final OrderStateMachine stateMachine;
    private final PaymentMapper paymentMapper;
    private final OrderItemMapper orderItemMapper;
    private final StockService stockService;
    private final FulfillmentMapper fulfillmentMapper;

    /**
     * 申请退款
     */
    @Transactional
    public Refund apply(Long userId, String orderNo, String reason) {
        Order order = orderService.getByOrderNo(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "订单不存在");
        }
        if (order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.SHIPPED
                && order.getStatus() != OrderStatus.SIGNED) {
            throw new BizException(ResultCode.REFUND_ERROR,
                    "订单当前状态[" + OrderStatus.desc(order.getStatus()) + "]不可申请退款");
        }
        // 状态机校验 + 订单置为退款中（条件更新防并发重复申请）
        int rows = orderService.markOrderRefunding(order);
        if (rows == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "订单状态已变化，请刷新后重试");
        }
        stateMachine.recordEvent(orderNo, order.getStatus(), OrderStatus.REFUNDING,
                OrderStateMachine.EVENT_APPLY_REFUND, reason);
        // 创建售后单
        Refund refund = new Refund();
        refund.setRefundNo(IdWorker.getIdStr());
        refund.setOrderNo(orderNo);
        refund.setUserId(userId);
        refund.setRefundAmount(order.getPayAmount());
        refund.setReason(reason);
        refund.setStatus(Constants.RefundStatus.APPLYING);
        refundMapper.insert(refund);
        log.info("退款申请成功 refundNo={} orderNo={}", refund.getRefundNo(), orderNo);
        return refund;
    }

    /**
     * 审核同意（生产为客服/系统审核，此处演示自动同意）
     */
    @Transactional
    public void approve(String refundNo, String remark) {
        Refund refund = refundMapper.selectOne(new QueryWrapper<Refund>().eq("refund_no", refundNo));
        if (refund == null) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单不存在");
        }
        if (refund.getStatus() != Constants.RefundStatus.APPLYING) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单状态不可审核");
        }
        int rows = refundMapper.updateStatus(refundNo, Constants.RefundStatus.APPLYING,
                Constants.RefundStatus.APPROVED, remark);
        if (rows == 0) {
            return;
        }
        executeRefund(refund);
    }

    /**
     * 执行退款：支付流水、售后单、订单状态、库存回补 全链路条件更新
     */
    private void executeRefund(Refund refund) {
        Payment payment = paymentMapper.selectOne(
                new QueryWrapper<Payment>().eq("order_no", refund.getOrderNo()));
        if (payment == null || payment.getStatus() != Constants.PaymentStatus.SUCCESS) {
            throw new BizException(ResultCode.REFUND_ERROR, "支付流水异常，无法退款");
        }
        // 1. 支付流水 2->4
        if (paymentMapper.markRefunded(payment.getPayNo()) == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "支付流水状态异常");
        }
        // 2. 售后单 -> 退款成功
        if (refundMapper.markRefundSuccess(refund.getRefundNo(), "退款成功") == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单状态异常");
        }
        // 3. 订单 70->80
        Order order = orderService.getByOrderNo(refund.getOrderNo());
        if (order == null || orderService.markOrderRefunded(order) == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "订单状态异常");
        }
        stateMachine.recordEvent(refund.getOrderNo(), OrderStatus.REFUNDING, OrderStatus.REFUNDED,
                OrderStateMachine.EVENT_REFUND_SUCCESS, "退款成功");
        // 4. 库存回补：未发货 -> 释放预扣；已发货 -> 直接回补
        boolean shipped = fulfillmentMapper.selectOne(
                new QueryWrapper<Fulfillment>().eq("order_no", refund.getOrderNo())) != null;
        List<OrderItem> items = orderItemMapper.selectList(
                new QueryWrapper<OrderItem>().eq("order_no", refund.getOrderNo()));
        for (OrderItem item : items) {
            if (shipped) {
                stockService.refundRelease(item.getProductId(), item.getQuantity(), refund.getOrderNo());
            } else {
                stockService.releaseDeduct(item.getProductId(), item.getQuantity(), refund.getOrderNo(), "退款回补");
            }
        }
        log.info("退款执行完成 refundNo={} orderNo={} amount={}",
                refund.getRefundNo(), refund.getOrderNo(), refund.getRefundAmount());
    }

    /**
     * 审核拒绝：订单回退已支付（可重新申请）
     */
    @Transactional
    public void reject(String refundNo, String remark) {
        Refund refund = refundMapper.selectOne(new QueryWrapper<Refund>().eq("refund_no", refundNo));
        if (refund == null || refund.getStatus() != Constants.RefundStatus.APPLYING) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单状态不可审核");
        }
        refundMapper.updateStatus(refundNo, Constants.RefundStatus.APPLYING,
                Constants.RefundStatus.REJECTED, remark);
        Order order = orderService.getByOrderNo(refund.getOrderNo());
        if (order != null && orderService.markOrderPaidFromRefund(order) > 0) {
            stateMachine.recordEvent(refund.getOrderNo(), OrderStatus.REFUNDING, OrderStatus.PAID,
                    OrderStateMachine.EVENT_REFUND_REJECT, "售后被拒绝，订单回退已支付");
        }
    }

    /** 售后单分页（用户） */
    public Page<Refund> pageByUser(Long userId, int page, int size) {
        QueryWrapper<Refund> qw = new QueryWrapper<>();
        qw.eq("user_id", userId).orderByDesc("created_at");
        return refundMapper.selectPage(new Page<>(page, size), qw);
    }

    /** 待审核售后单（管理端） */
    public List<Refund> pendingList() {
        return refundMapper.selectList(new QueryWrapper<Refund>()
                .eq("status", Constants.RefundStatus.APPLYING)
                .orderByAsc("created_at"));
    }
}
