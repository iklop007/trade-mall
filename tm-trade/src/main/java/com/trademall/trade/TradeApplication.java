package com.trademall.trade;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 交易中心：订单聚合根（状态机 + 条件更新）+ 履约 + 售后，
 * G1 下单 / G3 退款 / G4 秒杀建单 全局事务 TM，RocketMQ 事件消费者。
 */
@EnableDubbo
@SpringBootApplication
@MapperScan("com.trademall.trade.**.mapper")
public class TradeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeApplication.class, args);
    }
}
