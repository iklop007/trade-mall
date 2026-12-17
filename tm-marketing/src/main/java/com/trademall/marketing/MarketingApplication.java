package com.trademall.marketing;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 营销中心：优惠券（TCC 资源）+ 秒杀（限流 + Lua 扣减 + 异步建单消息）
 */
@EnableDubbo
@SpringBootApplication
@MapperScan("com.trademall.marketing.**.mapper")
public class MarketingApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketingApplication.class, args);
    }
}
