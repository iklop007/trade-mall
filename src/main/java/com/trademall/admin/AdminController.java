package com.trademall.admin;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.Result;
import com.trademall.common.ResultCode;
import com.trademall.coupon.mapper.UserCouponMapper;
import com.trademall.limiter.ChaosService;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.order.mapper.OrderMapper;
import com.trademall.outbox.entity.OutboxMessage;
import com.trademall.outbox.mapper.OutboxMapper;
import com.trademall.recon.ReconService;
import com.trademall.recon.entity.ReconDiff;
import com.trademall.recon.entity.ReconTask;
import com.trademall.recon.mapper.ReconDiffMapper;
import com.trademall.refund.RefundService;
import com.trademall.refund.entity.Refund;
import com.trademall.refund.mapper.RefundMapper;
import com.trademall.seckill.SeckillService;
import com.trademall.seckill.entity.SeckillActivity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 运营后台：数据总览 / 秒杀活动管理 / 对账 / 混沌演练。
 * 生产环境为独立的运营平台 + 统一权限体系（RBAC），此处为演示简化。
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final OrderMapper orderMapper;
    private final RefundMapper refundMapper;
    private final ReconService reconService;
    private final ReconDiffMapper reconDiffMapper;
    private final OutboxMapper outboxMapper;
    private final UserCouponMapper userCouponMapper;
    private final SeckillService seckillService;
    private final ChaosService chaosService;

    public record SeckillActivityRequest(String name, Long productId, BigDecimal seckillPrice,
                                         Integer stockTotal, Integer limitPerUser,
                                         @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
                                         @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
    }

    public record ChaosCouponRequest(Boolean fail) {
    }

    public record ChaosPaymentRequest(Integer failRate, Boolean tamper) {
    }

    public record HandleDiffRequest(String remark) {
    }

    /** 数据总览 */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        LocalDateTime todayStart = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);
        Map<String, Object> data = new HashMap<>();
        data.put("todayOrders", orderMapper.selectCount(new QueryWrapper<Order>()
                .ge("created_at", todayStart)));
        data.put("waitPayOrders", orderMapper.selectCount(new QueryWrapper<Order>()
                .eq("status", OrderStatus.WAIT_PAY)));
        List<Order> paidToday = orderMapper.selectList(new QueryWrapper<Order>()
                .ge("pay_time", todayStart));
        data.put("todayPayAmount", paidToday.stream()
                .map(Order::getPayAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        data.put("pendingRefunds", refundMapper.selectCount(new QueryWrapper<Refund>()
                .eq("status", Constants.RefundStatus.APPLYING)));
        data.put("openDiffs", reconDiffMapper.selectCount(new QueryWrapper<ReconDiff>()
                .eq("status", 0)));
        data.put("deadMessages", outboxMapper.selectCount(new QueryWrapper<OutboxMessage>()
                .eq("status", Constants.OutboxStatus.DEAD)));
        data.put("couponPending", userCouponMapper.selectCount(new QueryWrapper<com.trademall.coupon.entity.UserCoupon>()
                .eq("status", 1)));
        return Result.ok(data);
    }

    /** 创建秒杀活动 */
    @PostMapping("/seckill/activity")
    public Result<SeckillActivity> createSeckillActivity(@RequestBody SeckillActivityRequest req) {
        if (req.startTime() == null || req.endTime() == null || req.startTime().isAfter(req.endTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "活动时间不合法");
        }
        return Result.ok(seckillService.createActivity(req.name(), req.productId(), req.seckillPrice(),
                req.stockTotal(), req.limitPerUser(), req.startTime(), req.endTime()));
    }

    /** 手动触发对账 */
    @PostMapping("/recon/run")
    public Result<ReconTask> runRecon(@RequestParam(required = false)
                                      @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate bizDate) {
        return Result.ok(reconService.runRecon(bizDate == null ? LocalDate.now() : bizDate));
    }

    /** 对账任务列表 */
    @GetMapping("/recon/tasks")
    public Result<Page<ReconTask>> reconTasks(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reconService.pageTasks(page, size));
    }

    /** 对账差异列表 */
    @GetMapping("/recon/diffs")
    public Result<Page<ReconDiff>> reconDiffs(@RequestParam(required = false) Long taskId,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reconService.pageDiffs(taskId, page, size));
    }

    /** 处理差异 */
    @PostMapping("/recon/diff/{id}/handle")
    public Result<Void> handleDiff(@PathVariable Long id, @RequestBody HandleDiffRequest req) {
        int rows = reconDiffMapper.markHandled(id, req.remark() == null ? "已处理" : req.remark());
        if (rows == 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "差异记录不存在或已处理");
        }
        return Result.ok();
    }

    /** 死信消息列表（人工介入） */
    @GetMapping("/outbox/dead")
    public Result<List<OutboxMessage>> deadMessages() {
        return Result.ok(outboxMapper.selectList(new QueryWrapper<OutboxMessage>()
                .eq("status", Constants.OutboxStatus.DEAD).orderByAsc("id")));
    }

    /** 死信消息重新投递 */
    @PostMapping("/outbox/{id}/requeue")
    public Result<Void> requeue(@PathVariable Long id) {
        int rows = outboxMapper.requeue(id);
        if (rows == 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "消息不存在或非死信状态");
        }
        return Result.ok();
    }

    /** 混沌演练：营销服务故障开关 */
    @PostMapping("/chaos/coupon")
    public Result<Void> chaosCoupon(@RequestBody ChaosCouponRequest req) {
        chaosService.setCouponFail(Boolean.TRUE.equals(req.fail()));
        log.warn("【混沌演练】营销服务故障开关 -> {}", req.fail());
        return Result.ok();
    }

    /** 混沌演练：支付渠道故障率/金额篡改 */
    @PostMapping("/chaos/payment")
    public Result<Void> chaosPayment(@RequestBody ChaosPaymentRequest req) {
        if (req.failRate() != null) {
            chaosService.setPaymentFailRate(req.failRate());
        }
        if (req.tamper() != null) {
            chaosService.setPaymentAmountTamper(req.tamper());
        }
        log.warn("【混沌演练】支付故障注入 failRate={}% tamper={}",
                chaosService.getPaymentFailRate(), chaosService.isPaymentAmountTamper());
        return Result.ok();
    }

    /** 混沌演练：全部恢复 */
    @PostMapping("/chaos/reset")
    public Result<Void> chaosReset() {
        chaosService.resetAll();
        log.warn("【混沌演练】全部故障注入已恢复");
        return Result.ok();
    }

    /** 混沌演练状态 */
    @GetMapping("/chaos/status")
    public Result<Map<String, Object>> chaosStatus() {
        Map<String, Object> data = new HashMap<>();
        data.put("couponFail", chaosService.isCouponFail());
        data.put("paymentFailRate", chaosService.getPaymentFailRate());
        data.put("paymentAmountTamper", chaosService.isPaymentAmountTamper());
        return Result.ok(data);
    }
}
