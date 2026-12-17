package com.trademall.marketing.interfaces.rest;

import com.trademall.common.Result;
import com.trademall.common.web.UserContext;
import com.trademall.marketing.application.CouponAppService;
import com.trademall.marketing.domain.coupon.Coupon;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/coupon")
@RequiredArgsConstructor
public class CouponController {

    private final CouponAppService couponAppService;

    @GetMapping("/list")
    public Result<List<Coupon>> list() {
        return Result.ok(couponAppService.listAvailable());
    }

    @GetMapping("/my")
    public Result<List<CouponAppService.CouponVO>> my(@RequestParam(required = false) Integer status) {
        return Result.ok(couponAppService.myCoupons(UserContext.getUserId(), status));
    }

    @PostMapping("/receive/{couponId}")
    public Result<Void> receive(@PathVariable Long couponId) {
        couponAppService.receive(UserContext.getUserId(), couponId);
        return Result.ok();
    }
}
