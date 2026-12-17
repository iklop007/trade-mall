package com.trademall.marketing.infrastructure.cache;

import com.trademall.marketing.domain.seckill.SeckillActivity;
import com.trademall.marketing.infrastructure.persistence.mapper.SeckillActivityMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 秒杀活动库存 Redis 缓存：seckill:stock:{activityId}（string）。
 * DB（stock_sold 条件更新）是防超卖根本防线，Redis 仅快路径；
 * 失真由 SeckillStockSyncJob 按 stock_total - stock_sold 重刷自愈。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisSeckillCache {

    private static final String KEY_PREFIX = "seckill:stock:";

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> seckillDeductScript;
    private final SeckillActivityMapper activityMapper;

    public void warmActivity(SeckillActivity activity) {
        int remaining = activity.getStockTotal() - activity.getStockSold();
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + activity.getId(), String.valueOf(remaining));
        } catch (Exception e) {
            log.warn("秒杀库存预热失败 activityId={}", activity.getId(), e);
        }
    }

    /**
     * Lua 原子扣减。
     * @return 1 成功；0 售罄；-1 未预热（调用方预热后重试）
     */
    public int deduct(Long activityId) {
        try {
            Long r = redisTemplate.execute(seckillDeductScript, List.of(KEY_PREFIX + activityId));
            return r == null ? -1 : r.intValue();
        } catch (Exception e) {
            log.warn("秒杀库存缓存异常，降级纯 DB activityId={}", activityId, e);
            return -1;
        }
    }

    /** 扣减 + 未预热自动重试（Redis 异常时返回 -1，调用方跳过、DB 兜底） */
    public int deductWithWarmup(SeckillActivity activity) {
        int r = deduct(activity.getId());
        if (r == -1) {
            warmActivity(activity);
            r = deduct(activity.getId());
        }
        return r;
    }

    /** Redis 补偿 +1（事务回滚时恢复活动库存） */
    public void increment(Long activityId) {
        try {
            redisTemplate.opsForValue().increment(KEY_PREFIX + activityId);
        } catch (Exception e) {
            log.warn("秒杀库存补偿失败 activityId={}", activityId, e);
        }
    }

    /** 按 DB 重刷（bindOrder 后 / 周期对账） */
    public void sync(Long activityId) {
        SeckillActivity a = activityMapper.selectById(activityId);
        if (a != null) {
            warmActivity(a);
        }
    }

    public Integer getRemaining(SeckillActivity a) {
        try {
            String v = redisTemplate.opsForValue().get(KEY_PREFIX + a.getId());
            if (v != null) {
                return Math.max(0, Integer.parseInt(v));
            }
        } catch (Exception ignored) {
        }
        return Math.max(0, a.getStockTotal() - a.getStockSold());
    }
}
