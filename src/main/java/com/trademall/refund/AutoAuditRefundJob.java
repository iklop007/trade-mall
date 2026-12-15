package com.trademall.refund;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.Constants;
import com.trademall.refund.entity.Refund;
import com.trademall.refund.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 售后自动审核任务（演示用）：
 * 申请超过 N 秒的售后单自动审核通过并执行退款。
 * 生产环境为人工审核 + 退款通道（原路退回，T+0/T+1 到账）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoAuditRefundJob {

    private final RefundMapper refundMapper;
    private final RefundService refundService;

    @Value("${trade.refund.auto-audit-seconds}")
    private long autoAuditSeconds;

    @Scheduled(fixedDelay = 10_000)
    public void autoAudit() {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(autoAuditSeconds);
        List<Refund> refunds = refundMapper.selectList(new QueryWrapper<Refund>()
                .eq("status", Constants.RefundStatus.APPLYING)
                .le("created_at", deadline)
                .last("LIMIT 20"));
        for (Refund refund : refunds) {
            try {
                refundService.approve(refund.getRefundNo(), "系统自动审核通过");
            } catch (Exception e) {
                log.warn("自动审核失败 refundNo={}", refund.getRefundNo(), e);
            }
        }
    }
}
