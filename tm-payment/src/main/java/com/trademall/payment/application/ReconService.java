package com.trademall.payment.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Constants;
import com.trademall.payment.domain.payment.Payment;
import com.trademall.payment.domain.recon.ChannelBill;
import com.trademall.payment.domain.recon.ReconDiff;
import com.trademall.payment.domain.recon.ReconTask;
import com.trademall.payment.infrastructure.persistence.mapper.ChannelBillMapper;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import com.trademall.payment.infrastructure.persistence.mapper.ReconDiffMapper;
import com.trademall.payment.infrastructure.persistence.mapper.ReconTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对账域 —— 数据一致性与资损防控的最后防线。
 *
 * 微服务改造（幂等修复，隐患 6）：
 *  - t_recon_task 唯一键 (biz_date, task_type)：同一天重复触发不产生重复任务/差异
 *  - 进行中的任务直接返回（并发保护）；已完成/失败的任务删除旧差异后重置重算
 *  - 任务状态更新与差异插入同一本地事务，异常整体回滚不留半成品
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconService {

    private final ReconTaskMapper taskMapper;
    private final ReconDiffMapper diffMapper;
    private final PaymentMapper paymentMapper;
    private final ChannelBillMapper channelBillMapper;

    /** 执行对账（幂等） */
    @Transactional(rollbackFor = Exception.class)
    public ReconTask runRecon(LocalDate bizDate) {
        // 1. 尝试创建任务（唯一键 uk_biz_date_type）
        ReconTask task = new ReconTask();
        task.setBizDate(bizDate);
        task.setTaskType(1);
        task.setStatus(1);
        task.setTotalCount(0);
        task.setDiffCount(0);
        try {
            taskMapper.insert(task);
        } catch (DuplicateKeyException e) {
            task = taskMapper.selectOne(new QueryWrapper<ReconTask>()
                    .eq("biz_date", bizDate).eq("task_type", 1));
            if (task == null) {
                throw e;
            }
            if (task.getStatus() == 1) {
                log.info("对账任务进行中，跳过重复触发 bizDate={}", bizDate);
                return task;
            }
            // 已完成/失败：删除旧差异，重置重算
            diffMapper.delete(new QueryWrapper<ReconDiff>().eq("task_id", task.getId()));
            task.setStatus(1);
            task.setTotalCount(0);
            task.setDiffCount(0);
            task.setErrorMsg("");
            task.setStartedAt(LocalDateTime.now());
            task.setFinishedAt(null);
            taskMapper.updateById(task);
        }
        try {
            // 平台侧：当日成功/已退款的支付流水
            List<Payment> payments = paymentMapper.selectList(new QueryWrapper<Payment>()
                    .in("status", Constants.PaymentStatus.SUCCESS, Constants.PaymentStatus.REFUNDED)
                    .ne("channel_trade_no", "")
                    .apply("DATE(pay_time) = {0}", bizDate));
            Map<String, BigDecimal> platformMap = new HashMap<>();
            for (Payment p : payments) {
                platformMap.put(p.getChannelTradeNo(), p.getPayAmount());
            }
            // 渠道侧：当日账单
            List<ChannelBill> bills = channelBillMapper.selectList(new QueryWrapper<ChannelBill>()
                    .eq("bill_date", bizDate));
            Map<String, BigDecimal> channelMap = new HashMap<>();
            for (ChannelBill b : bills) {
                channelMap.put(b.getChannelTradeNo(), b.getAmount());
            }
            // 双向比对
            int diffCount = 0;
            for (Map.Entry<String, BigDecimal> e : platformMap.entrySet()) {
                if (!channelMap.containsKey(e.getKey())) {
                    insertDiff(task.getId(), bizDate, e.getKey(),
                            Constants.ReconDiff.PLATFORM_ONLY, e.getValue(), BigDecimal.ZERO);
                    diffCount++;
                } else if (channelMap.get(e.getKey()).compareTo(e.getValue()) != 0) {
                    insertDiff(task.getId(), bizDate, e.getKey(),
                            Constants.ReconDiff.AMOUNT_MISMATCH, e.getValue(), channelMap.get(e.getKey()));
                    diffCount++;
                }
            }
            for (Map.Entry<String, BigDecimal> e : channelMap.entrySet()) {
                if (!platformMap.containsKey(e.getKey())) {
                    insertDiff(task.getId(), bizDate, e.getKey(),
                            Constants.ReconDiff.CHANNEL_ONLY, BigDecimal.ZERO, e.getValue());
                    diffCount++;
                }
            }
            task.setTotalCount(platformMap.size() + (int) channelMap.entrySet().stream()
                    .filter(e -> !platformMap.containsKey(e.getKey())).count());
            task.setDiffCount(diffCount);
            task.setStatus(2);
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            log.info("对账完成 bizDate={} 总笔数={} 差异={}", bizDate, task.getTotalCount(), diffCount);
            return task;
        } catch (Exception e) {
            log.error("对账执行失败 bizDate={}", bizDate, e);
            task.setStatus(3);
            task.setErrorMsg(e.getMessage() == null ? "未知错误"
                    : e.getMessage().substring(0, Math.min(200, e.getMessage().length())));
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            return task;
        }
    }

    private void insertDiff(Long taskId, LocalDate bizDate, String bizKey, int diffType,
                            BigDecimal platformAmount, BigDecimal channelAmount) {
        ReconDiff diff = new ReconDiff();
        diff.setTaskId(taskId);
        diff.setBizDate(bizDate);
        diff.setBizKey(bizKey);
        diff.setDiffType(diffType);
        diff.setPlatformAmount(platformAmount);
        diff.setChannelAmount(channelAmount);
        diff.setStatus(0);
        diffMapper.insert(diff);
    }

    public Page<ReconTask> pageTasks(int page, int size) {
        return taskMapper.selectPage(new Page<>(page, size),
                new QueryWrapper<ReconTask>().orderByDesc("id"));
    }

    public Page<ReconDiff> pageDiffs(Long taskId, int page, int size) {
        QueryWrapper<ReconDiff> qw = new QueryWrapper<>();
        if (taskId != null) {
            qw.eq("task_id", taskId);
        }
        qw.orderByAsc("status").orderByAsc("id");
        return diffMapper.selectPage(new Page<>(page, size), qw);
    }

    public int handleDiff(Long id, String remark) {
        return diffMapper.markHandled(id, remark == null ? "已处理" : remark);
    }
}
