package com.trademall.trade.infrastructure.job;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.Constants;
import com.trademall.trade.application.RefundAppService;
import com.trademall.trade.domain.refund.Refund;
import com.trademall.trade.infrastructure.persistence.mapper.RefundMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 售后自动审核任务（演示用）：申请超过 N 秒自动审核通过并执行 G3 退款全局事务。
 * 生产环境为人工审核 + 退款通道（原路退回）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoAuditRefundJob {

    private final RefundMapper refundMapper;
    private final RefundAppService refundAppService;

    @Value("${trade.refund.auto-audit-seconds}")
    private long autoAuditSeconds;

    @Scheduled(fixedDelay = 10_000)
    @SchedulerLock(name = "trade-auto-audit-refund", lockAtLeastFor = "PT5S", lockAtMostFor = "PT50S")
    public void autoAudit() {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(autoAuditSeconds);
        List<Refund> refunds = refundMapper.selectList(new QueryWrapper<Refund>()
                .eq("status", Constants.RefundStatus.APPLYING)
                .le("created_at", deadline)
                .orderByAsc("created_at")
                .last("LIMIT 20"));
        for (Refund refund : refunds) {
            try {
                refundAppService.approve(refund.getRefundNo(), "系统自动审核通过");
            } catch (Exception e) {
                log.warn("自动审核失败（下轮重试） refundNo={} err={}", refund.getRefundNo(), e.getMessage());
            }
        }
    }
}
