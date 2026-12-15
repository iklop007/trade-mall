package com.trademall;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 电商交易系统启动类
 *
 * 架构说明：当前为"模块化单体"形态，按领域分包（product/cart/coupon/order/stock/payment/...），
 * 领域间通过本地消息表（t_outbox）异步解耦，为后续微服务拆分预留边界。
 * 详见 docs/01-总体架构设计.md
 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.trademall.**.mapper")
public class TradeMallApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeMallApplication.class, args);
    }
}
