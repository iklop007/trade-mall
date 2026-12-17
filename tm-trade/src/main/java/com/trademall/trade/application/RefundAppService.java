package com.trademall.trade.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.api.payment.dto.PaymentDTO;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.trade.application.local.RefundLocalService;
import com.trademall.trade.application.tx.RefundTxService;
import com.trademall.trade.application.tx.RefundTxService.RefundApproveCmd;
import com.trademall.trade.domain.refund.Refund;
import com.trademall.trade.infrastructure.persistence.mapper.RefundMapper;
import com.trademall.trade.infrastructure.rpc.PaymentFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 售后应用服务：申请（本地事务）、审核（G3 全局事务编排）、查询。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundAppService {

    private final RefundMapper refundMapper;
    private final RefundLocalService refundLocalService;
    private final RefundTxService refundTxService;
    private final PaymentFacade paymentFacade;

    /** 申请退款（本地事务：订单→70 + 售后单落库） */
    public Refund apply(Long userId, String orderNo, String reason) {
        return refundLocalService.applyRefund(userId, orderNo, reason, IdWorker.getIdStr());
    }

    /**
     * 审核同意（HTTP 与自动审核任务共用）：预检 → G3 全局事务。
     * 失败回滚后售后单保持申请中，自动审核下轮重试。
     */
    public void approve(String refundNo, String remark) {
        Refund refund = refundMapper.selectOne(new QueryWrapper<Refund>().eq("refund_no", refundNo));
        if (refund == null) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单不存在");
        }
        if (refund.getStatus() != Constants.RefundStatus.APPLYING) {
            throw new BizException(ResultCode.REFUND_ERROR, "售后单状态不可审核");
        }
        PaymentDTO payment = paymentFacade.getByOrderNo(refund.getOrderNo());
        if (payment == null || payment.getStatus() != Constants.PaymentStatus.SUCCESS) {
            throw new BizException(ResultCode.REFUND_ERROR, "支付流水异常，无法退款");
        }
        RefundApproveCmd cmd = new RefundApproveCmd(refundNo, refund.getOrderNo(),
                payment.getPayNo(), refund.getRefundAmount(), remark);
        refundTxService.approveGlobal(cmd);
        log.info("退款审核通过并执行完成 refundNo={}", refundNo);
    }

    /** 审核拒绝（本地事务：售后单 1→3 + 订单 70→20） */
    public void reject(String refundNo, String remark) {
        refundLocalService.rejectRefund(refundNo, remark);
    }

    /** 售后单分页（用户） */
    public Page<Refund> pageByUser(Long userId, int page, int size) {
        return refundMapper.selectPage(new Page<>(page, size),
                new QueryWrapper<Refund>().eq("user_id", userId).orderByDesc("created_at"));
    }

    /** 待审核售后单（管理端） */
    public List<Refund> pendingList() {
        return refundMapper.selectList(new QueryWrapper<Refund>()
                .eq("status", Constants.RefundStatus.APPLYING)
                .orderByAsc("created_at"));
    }
}
