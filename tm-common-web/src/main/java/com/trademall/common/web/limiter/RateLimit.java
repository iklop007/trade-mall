package com.trademall.common.web.limiter;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口限流注解（Redis 滑动窗口实现，见 {@link RateLimitAspect}）。
 * 生产环境对应 Sentinel 的 @SentinelResource + 控制台动态规则，
 * 此处为演示最小闭环：注解声明 -> AOP 切面 -> Lua 原子计数。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /** 限流维度 key（如 "order:create"、"seckill:buy"） */
    String key();

    /** 窗口内最大请求数 */
    int limit();

    /** 窗口大小（秒），默认 1s */
    int windowSeconds() default 1;
}
