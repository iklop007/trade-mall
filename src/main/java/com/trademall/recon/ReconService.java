package com.trademall.recon;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Constants;
import com.trademall.payment.entity.Payment;
import com.trademall.payment.mapper.PaymentMapper;
import com.trademall.recon.entity.ChannelBill;
import com.trademall.recon.entity.ReconDiff;
import com.trademall.recon.entity.ReconTask;
import com.trademall.recon.mapper.ChannelBillMapper;
import com.trademall.recon.mapper.ReconDiffMapper;
import com.trademall.recon.mapper.ReconTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对账域 —— 数据一致性与资损防控的最后防线。
 *
 * 对账模型：
 *   - 我方（平台）数据：t_payment 支付流水（成功/已退款）
 *   - 他方（渠道）数据：t_channel_bill 渠道账单（生产为渠道对账文件）
 *   - 差异三类：平台有渠道无 / 渠道有平台无 / 金额不一致
 *
 * 生产化差异：正式环境为 T+1 文件对账 + 小时级准实时对账，
 * 差异自动分级告警 + 工单流转，见 docs/06-对账与资损防控.md
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconService {

    private final ReconTaskMapper taskMapper;
    private final ReconDiffMapper diffMapper;
    private final PaymentMapper paymentMapper;
    private final ChannelBillMapper channelBillMapper;

    /**
     * 执行对账
     */
    public ReconTask runRecon(LocalDate bizDate) {
        ReconTask task = new ReconTask();
        task.setBizDate(bizDate);
        task.setTaskType(1);
        task.setStatus(1);
        task.setTotalCount(0);
        task.setDiffCount(0);
        taskMapper.insert(task);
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
            task.setErrorMsg(e.getMessage() == null ? "未知错误" : e.getMessage().substring(0, Math.min(200, e.getMessage().length())));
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
}
