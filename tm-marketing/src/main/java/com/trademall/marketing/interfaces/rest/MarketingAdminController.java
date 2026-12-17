package com.trademall.marketing.interfaces.rest;

import com.trademall.common.Result;
import com.trademall.marketing.application.SeckillAppService;
import com.trademall.marketing.domain.seckill.SeckillActivity;
import com.trademall.marketing.infrastructure.chaos.MarketingChaosState;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 营销域管理端（网关路由 /api/admin/seckill/**、/api/admin/chaos/coupon）
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class MarketingAdminController {

    private final SeckillAppService seckillAppService;
    private final MarketingChaosState chaosState;

    /** 创建秒杀活动 */
    @PostMapping("/seckill/activity")
    public Result<SeckillActivity> createActivity(@RequestBody Map<String, Object> body) {
        SeckillActivity activity = seckillAppService.createActivity(
                (String) body.get("name"),
                Long.valueOf(body.get("productId").toString()),
                new java.math.BigDecimal(body.get("seckillPrice").toString()),
                Integer.valueOf(body.get("stockTotal").toString()),
                body.get("limitPerUser") == null ? null : Integer.valueOf(body.get("limitPerUser").toString()),
                java.time.LocalDateTime.parse((String) body.get("startTime")),
                java.time.LocalDateTime.parse((String) body.get("endTime")));
        return Result.ok(activity);
    }

    /** 混沌演练：营销服务故障开关 */
    @PostMapping("/chaos/coupon")
    public Result<Void> couponChaos(@RequestBody Map<String, Object> body) {
        boolean fail = Boolean.parseBoolean(String.valueOf(body.getOrDefault("fail", false)));
        chaosState.setCouponFail(fail);
        return Result.ok();
    }
}
