package com.trademall.common.web.limiter;

import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 限流切面：滑动窗口限流（Redis ZSET + Lua 原子执行）。
 *  - 单机限流可用 Guava RateLimiter，分布式必须用集中式计数（Redis）
 *  - 滑动窗口比固定窗口更平滑，避免窗口边界流量突刺
 *  - Redis 故障时降级放行（fail-open），由上游熔断/DB 兜底保证安全
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private static final String KEY_PREFIX = "ratelimit:";

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> rateLimitScript;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint pjp, RateLimit rateLimit) throws Throwable {
        String key = KEY_PREFIX + rateLimit.key();
        long now = System.currentTimeMillis();
        // ZSET member 必须唯一：时间戳 + 随机数
        String member = now + "-" + ThreadLocalRandom.current().nextLong();
        try {
            Long allowed = redisTemplate.execute(rateLimitScript, List.of(key),
                    String.valueOf(now),
                    String.valueOf(rateLimit.windowSeconds()),
                    String.valueOf(rateLimit.limit()),
                    member);
            if (allowed != null && allowed == 0L) {
                log.warn("接口限流拦截 key={}, limit={}/{}s", rateLimit.key(), rateLimit.limit(), rateLimit.windowSeconds());
                throw new BizException(ResultCode.RATE_LIMIT);
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // Redis 故障降级放行：限流是保护手段，不能因限流组件故障阻断核心链路
            log.error("限流组件异常，降级放行 key={}", rateLimit.key(), e);
        }
        return pjp.proceed();
    }
}
