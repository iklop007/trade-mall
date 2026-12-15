package com.trademall.refund;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.trademall.common.Result;
import com.trademall.common.UserContext;
import com.trademall.refund.entity.Refund;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/refund")
@RequiredArgsConstructor
public class RefundController {

    private final RefundService refundService;

    public record RefundApplyRequest(String orderNo, String reason) {
    }

    /** 申请退款 */
    @PostMapping("/apply")
    public Result<Refund> apply(@RequestBody RefundApplyRequest request) {
        return Result.ok(refundService.apply(UserContext.getUserId(), request.orderNo(), request.reason()));
    }

    /** 我的售后单 */
    @GetMapping("/page")
    public Result<Page<Refund>> page(@RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(refundService.pageByUser(UserContext.getUserId(), page, size));
    }

    /** 待审核列表（管理端） */
    @GetMapping("/pending")
    public Result<List<Refund>> pending() {
        return Result.ok(refundService.pendingList());
    }

    /** 审核同意 */
    @PostMapping("/{refundNo}/approve")
    public Result<Void> approve(@PathVariable String refundNo) {
        refundService.approve(refundNo, "审核通过");
        return Result.ok();
    }

    /** 审核拒绝 */
    @PostMapping("/{refundNo}/reject")
    public Result<Void> reject(@PathVariable String refundNo) {
        refundService.reject(refundNo, "不符合退款条件");
        return Result.ok();
    }
}
