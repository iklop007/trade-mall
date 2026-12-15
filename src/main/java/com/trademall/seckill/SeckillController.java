package com.trademall.seckill;

import com.trademall.common.Result;
import com.trademall.common.UserContext;
import com.trademall.limiter.RateLimit;
import com.trademall.seckill.entity.SeckillActivity;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/seckill")
@RequiredArgsConstructor
public class SeckillController {

    private final SeckillService seckillService;

    /** 活动列表 */
    @GetMapping("/activity/list")
    public Result<List<SeckillService.ActivityVO>> list() {
        return Result.ok(seckillService.listActivities());
    }

    /** 活动详情（含剩余库存） */
    @GetMapping("/activity/{id}")
    public Result<SeckillService.ActivityVO> detail(@PathVariable Long id) {
        return Result.ok(seckillService.getActivity(id));
    }

    /**
     * 抢购（限流 + 防重 + Redis 扣减 + 异步下单）
     * 限流值演示用，生产按活动热度与系统容量动态配置
     */
    @PostMapping("/buy")
    @RateLimit(key = "seckill:buy", limit = 100, windowSeconds = 1)
    public Result<Map<String, Object>> buy(@RequestBody Map<String, Object> body) {
        Long activityId = Long.valueOf(body.get("activityId").toString());
        return Result.ok(seckillService.buy(UserContext.getUserId(), activityId));
    }
}
