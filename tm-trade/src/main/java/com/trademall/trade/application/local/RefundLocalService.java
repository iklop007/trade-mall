package com.trademall.trade.application.local;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.trade.dto.AutoRefundCmd;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.trade.domain.order.Order;
import com.trademall.trade.domain.order.OrderStateMachine;
import com.trademall.trade.domain.order.OrderStatus;
import com.trademall.trade.domain.refund.Refund;
import com.trademall.trade.infrastructure.persistence.mapper.OrderMapper;
import com.trademall.trade.infrastructure.persistence.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 售后本地服务：申请（订单→70 + 售后单）、拒绝（70→20）、G3 本地分支（退款单 1→4 + 订单 70→80）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundLocalService {

    private final RefundMapper refundMapper;
    private final OrderMapper orderMapper;
    private final OrderStateMachine stateMachine;

    /** 申请退款：订单 20/30/40→70（条件更新防并发重复申请）+ 售后单落库 */
    @Transactional(rollbackFor = Exception.class)
    public Refund applyRefund(Long userId, String orderNo, String reason, String refundNo) {
        Order order = orderMapper.selectOne(new QueryWrapper<Order>().eq("order_no", orderNo));
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "订单不存在");
        }
        if (order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.SHIPPED
                && order.getStatus() != OrderStatus.SIGNED) {
            throw new BizException(ResultCode.REFUND_ERROR,
                    "订单当前状态[" + OrderStatus.desc(order.getStatus()) + "]不可申请退款");
        }
        int rows = orderMapper.markRefunding(orderNo, order.getStatus(), order.getVersion());
        if (rows == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "订单状态已变化，请刷新后重试");
        }
        stateMachine.recordEvent(orderNo, order.getStatus(), OrderStatus.REFUNDING,
                OrderStateMachine.EVENT_APPLY_REFUND, reason);
        Refund refund = new Refund();
        refund.setRefundNo(refundNo);
        refund.setOrderNo(orderNo);
        refund.setUserId(userId);
        refund.setRefundAmount(order.getPayAmount());
        refund.setReason(reason);
        refund.setStatus(Constants.RefundStatus.APPLYING);
        refundMapper.insert(refund);
        log.info("退款申请成功 refundNo={} orderNo={}", refundNo, orderNo);
        return refund;
    }

    /** 拒绝：售后单 1→3 + 订单 70→20（可重新申请） */
    @Transactional(rollbackFor = Exception.class)
    public void rejectRefund(String refundNo, String remark) {
        Refund refund = refundMapper.selectOne(new QueryWrapper<Refund>().eq("refund_no", refundNo));
        if (refund == null || refund.getStatus() != Constants.RefundStatus.APPLYING) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单状态不可审核");
        }
        refundMapper.updateStatus(refundNo, Constants.RefundStatus.APPLYING,
                Constants.RefundStatus.REJECTED, remark);
        Order order = orderMapper.selectOne(new QueryWrapper<Order>().eq("order_no", refund.getOrderNo()));
        if (order != null && orderMapper.markPaidFromRefund(order.getOrderNo(), order.getVersion()) > 0) {
            stateMachine.recordEvent(order.getOrderNo(), OrderStatus.REFUNDING, OrderStatus.PAID,
                    OrderStateMachine.EVENT_REFUND_REJECT, "售后被拒绝，订单回退已支付");
        }
    }

    /** G3 本地 AT 分支：退款单 1→4 + 订单 70→80 + 流水（全局回滚自动 undo） */
    @Transactional(rollbackFor = Exception.class)
    public void markRefundSuccess(String refundNo, String orderNo, String remark) {
        int rows = refundMapper.markRefundSuccess(refundNo, remark);
        if (rows == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单状态不允许退款");
        }
        Order order = orderMapper.selectOne(new QueryWrapper<Order>().eq("order_no", orderNo));
        if (order == null || orderMapper.markRefunded(orderNo, order.getVersion()) == 0) {
            throw new BizException(ResultCode.REFUND_ERROR, "订单状态异常");
        }
        stateMachine.recordEvent(orderNo, OrderStatus.REFUNDING, OrderStatus.REFUNDED,
                OrderStateMachine.EVENT_REFUND_SUCCESS, remark);
    }

    /** G2b 自动退款（支付成功但订单已关闭）：插成功态退款单，refundNo 唯一键幂等 */
    @Transactional(rollbackFor = Exception.class)
    public int createAutoRefund(AutoRefundCmd cmd) {
        Order order = orderMapper.selectOne(new QueryWrapper<Order>().eq("order_no", cmd.getOrderNo()));
        if (order == null || order.getStatus() != OrderStatus.CLOSED) {
            throw new BizException(ResultCode.REFUND_ERROR, "订单状态异常，无法自动退款");
        }
        Refund refund = new Refund();
        refund.setRefundNo(cmd.getRefundNo());
        refund.setOrderNo(cmd.getOrderNo());
        refund.setUserId(order.getUserId());
        refund.setRefundAmount(cmd.getAmount());
        refund.setReason(cmd.getReason());
        refund.setStatus(Constants.RefundStatus.SUCCESS);
        refund.setAuditRemark("自动退款（关单与支付并发兜底）");
        refund.setRefundTime(java.time.LocalDateTime.now());
        try {
            refundMapper.insert(refund);
        } catch (DuplicateKeyException e) {
            log.info("自动退款单已存在，幂等跳过 refundNo={}", cmd.getRefundNo());
            return 0;
        }
        return 1;
    }
}
