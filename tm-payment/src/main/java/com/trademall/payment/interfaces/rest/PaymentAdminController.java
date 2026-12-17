package com.trademall.payment.interfaces.rest;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.BizException;
import com.trademall.common.Result;
import com.trademall.common.ResultCode;
import com.trademall.payment.application.PaymentOpsAppService;
import com.trademall.payment.application.ReconService;
import com.trademall.payment.domain.recon.ReconDiff;
import com.trademall.payment.domain.recon.ReconTask;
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

import java.time.LocalDate;
import java.util.Map;

/**
 * 支付域管理端（网关路由 /api/admin/recon/**、/api/admin/chaos/payment）
 */
@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class PaymentAdminController {

    private final ReconService reconService;
    private final PaymentOpsAppService paymentOpsAppService;

    public record ChaosPaymentRequest(Integer failRate, Boolean tamper,
                                      Boolean callbackFailAfterConfirm, Boolean refundFail) {
    }

    public record HandleDiffRequest(String remark) {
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
        int rows = reconService.handleDiff(id, req.remark());
        if (rows == 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "差异记录不存在或已处理");
        }
        return Result.ok();
    }

    /** 混沌演练：支付渠道故障率/金额篡改（含 G2/G3 回滚验证开关） */
    @PostMapping("/chaos/payment")
    public Result<Void> chaosPayment(@RequestBody ChaosPaymentRequest req) {
        paymentOpsAppService.setPaymentChaos(req.failRate(), req.tamper());
        if (req.callbackFailAfterConfirm() != null) {
            paymentOpsAppService.setCallbackFailAfterConfirm(req.callbackFailAfterConfirm());
        }
        if (req.refundFail() != null) {
            paymentOpsAppService.setRefundFail(req.refundFail());
        }
        log.warn("【混沌演练】支付故障注入 failRate={}% tamper={} callbackFailAfterConfirm={} refundFail={}",
                req.failRate(), req.tamper(), req.callbackFailAfterConfirm(), req.refundFail());
        return Result.ok();
    }
}
