package com.trademall.common.mq.outbox;

import com.trademall.common.mq.MqMessageSender;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * Outbox 自动装配：注册 OutboxMapper（MapperScan 仅限本包，避免影响服务自身的 Mapper 扫描）
 * 与 OutboxPublisher/OutboxDispatcher/MqMessageSender（显式 @Import，
 * 不用 @ComponentScan —— MqMessageSender 在父包，包扫描会漏掉）。
 */
@AutoConfiguration
@MapperScan("com.trademall.common.mq.outbox")
@Import({OutboxPublisher.class, OutboxDispatcher.class, MqMessageSender.class})
public class OutboxAutoConfiguration {
}
