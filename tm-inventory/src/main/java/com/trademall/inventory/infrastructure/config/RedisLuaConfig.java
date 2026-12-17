package com.trademall.inventory.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

/**
 * 库存 Redis Lua 脚本注册（Redis 服务端单线程原子执行）
 */
@Configuration
public class RedisLuaConfig {

    @Bean
    public DefaultRedisScript<Long> stockDeductScript() {
        return script("lua/stock_deduct.lua");
    }

    @Bean
    public DefaultRedisScript<Long> stockReleaseScript() {
        return script("lua/stock_release.lua");
    }

    @Bean
    public DefaultRedisScript<Long> stockConfirmScript() {
        return script("lua/stock_confirm.lua");
    }

    @Bean
    public DefaultRedisScript<Long> stockRollbackScript() {
        return script("lua/stock_rollback.lua");
    }

    @Bean
    public DefaultRedisScript<Long> stockRefundScript() {
        return script("lua/stock_refund.lua");
    }

    @Bean
    public DefaultRedisScript<Long> stockConfirmCancelScript() {
        return script("lua/stock_confirm_cancel.lua");
    }

    @Bean
    public DefaultRedisScript<Long> stockRestockCancelScript() {
        return script("lua/stock_restock_cancel.lua");
    }

    private DefaultRedisScript<Long> script(String path) {
        DefaultRedisScript<Long> s = new DefaultRedisScript<>();
        s.setScriptSource(new ResourceScriptSource(new ClassPathResource(path)));
        s.setResultType(Long.class);
        return s;
    }
}
