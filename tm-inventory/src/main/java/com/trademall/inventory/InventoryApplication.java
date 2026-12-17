package com.trademall.inventory;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 库存中心：Redis Lua 快路径 + DB 条件更新兜底 + 预占台账（TCC 资源方）
 */
@EnableDubbo
@SpringBootApplication
@MapperScan("com.trademall.inventory.**.mapper")
public class InventoryApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryApplication.class, args);
    }
}
