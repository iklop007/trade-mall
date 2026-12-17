package com.trademall.marketing.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

/**
 * 营销域 Redis Lua 脚本注册：秒杀扣减（限流脚本在 tm-common-web RateLimitAutoConfiguration）
 */
@Configuration
public class RedisLuaConfig {

    @Bean
    public DefaultRedisScript<Long> seckillDeductScript() {
        return script("lua/seckill_deduct.lua");
    }

    private DefaultRedisScript<Long> script(String path) {
        DefaultRedisScript<Long> s = new DefaultRedisScript<>();
        s.setScriptSource(new ResourceScriptSource(new ClassPathResource(path)));
        s.setResultType(Long.class);
        return s;
    }
}
