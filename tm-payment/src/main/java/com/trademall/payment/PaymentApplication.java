package com.trademall.payment;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 支付中心：收银台 + 模拟渠道回调 + T+1 对账，
 * G2 支付回调入账 / G2b 关单自动退款 全局事务 TM。
 */
@EnableDubbo
@SpringBootApplication
@MapperScan("com.trademall.payment.**.mapper")
public class PaymentApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentApplication.class, args);
    }
}
