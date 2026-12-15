package com.trademall.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

/**
 * Redis Lua 脚本注册。
 * Lua 脚本在 Redis 服务端单线程原子执行，是"库存预扣/秒杀扣减/限流计数"并发正确性的基础。
 */
@Configuration
public class RedisConfig {

    /**
     * 库存预扣：available 转移到 locked（available 不足则失败）
     */
    @Bean
    public DefaultRedisScript<Long> stockDeductScript() {
        return script("lua/stock_deduct.lua");
    }

    /**
     * 库存回补：关单/退款时 locked 退回 available
     */
    @Bean
    public DefaultRedisScript<Long> stockReleaseScript() {
        return script("lua/stock_release.lua");
    }

    /**
     * 库存确认扣减：支付成功后 locked 减掉
     */
    @Bean
    public DefaultRedisScript<Long> stockConfirmScript() {
        return script("lua/stock_confirm.lua");
    }

    /**
     * 预扣补偿：下单 DB 失败时把 Redis 预扣回滚
     */
    @Bean
    public DefaultRedisScript<Long> stockRollbackScript() {
        return script("lua/stock_rollback.lua");
    }

    /**
     * 退款回补：available 与 total 同时增加（已确认扣减后退回）
     */
    @Bean
    public DefaultRedisScript<Long> stockRefundScript() {
        return script("lua/stock_refund.lua");
    }

    /**
     * 秒杀扣减：seckill:stock:{activityId} 原子 DECR
     */
    @Bean
    public DefaultRedisScript<Long> seckillDeductScript() {
        return script("lua/seckill_deduct.lua");
    }

    /**
     * 滑动窗口限流：ZSET 按毫秒时间戳计数
     */
    @Bean
    public DefaultRedisScript<Long> rateLimitScript() {
        return script("lua/rate_limit.lua");
    }

    private DefaultRedisScript<Long> script(String path) {
        DefaultRedisScript<Long> s = new DefaultRedisScript<>();
        s.setScriptSource(new ResourceScriptSource(new ClassPathResource(path)));
        s.setResultType(Long.class);
        return s;
    }
}
