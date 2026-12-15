package com.trademall.coupon;

import com.trademall.common.Result;
import com.trademall.common.UserContext;
import com.trademall.coupon.entity.Coupon;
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

    private final CouponService couponService;

    /** 可领取的券 */
    @GetMapping("/list")
    public Result<List<Coupon>> list() {
        return Result.ok(couponService.listAvailable());
    }

    /** 我的券 */
    @GetMapping("/my")
    public Result<List<CouponService.CouponVO>> my(@RequestParam(required = false) Integer status) {
        return Result.ok(couponService.myCoupons(UserContext.getUserId(), status));
    }

    @PostMapping("/receive/{couponId}")
    public Result<Void> receive(@PathVariable Long couponId) {
        couponService.receive(UserContext.getUserId(), couponId);
        return Result.ok();
    }
}
