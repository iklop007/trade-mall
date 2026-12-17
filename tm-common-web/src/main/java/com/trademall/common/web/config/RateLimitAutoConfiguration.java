package com.trademall.common.web.config;

import com.trademall.common.web.limiter.RateLimitAspect;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

/**
 * 限流组件自动装配：@RateLimit 注解切面 + 滑动窗口 Lua 脚本
 */
@AutoConfiguration
@Import(RateLimitAspect.class)
public class RateLimitAutoConfiguration {

    @Bean
    public DefaultRedisScript<Long> rateLimitScript() {
        DefaultRedisScript<Long> s = new DefaultRedisScript<>();
        s.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/rate_limit.lua")));
        s.setResultType(Long.class);
        return s;
    }
}
