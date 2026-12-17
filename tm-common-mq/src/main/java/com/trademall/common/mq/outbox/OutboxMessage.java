package com.trademall.common.mq.outbox;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 本地消息表实体（Transactional Outbox，投递语义）：
 * 与业务数据同事务写入，后台派发器投递到 RocketMQ，
 * 保证"业务成功则消息必达"，是最终一致性的核心。
 *
 * 状态：0 待投递 / 1 投递中（持有 30s 租约）/ 2 已投递 / 3 死信（需人工重投）。
 * 与旧单体的差异：id 改为雪花（支持跨服务死信聚合），status=2 语义由"已消费"改为"已投递"。
 */
@Data
@TableName("t_outbox")
public class OutboxMessage {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    /** 消息主题（= RocketMQ topic） */
    private String topic;
    /** 业务唯一键（消息去重） */
    private String bizKey;
    /** 消息体 JSON（MqEnvelope） */
    private String payload;
    /** 状态 0待投递 1投递中 2已投递 3死信 */
    private Integer status;
    /** 已重试次数 */
    private Integer retryCount;
    /** 最大重试次数 */
    private Integer maxRetry;
    /** 下次重试时间（投递中时为租约到期时间） */
    private LocalDateTime nextRetryTime;
    /** 最近一次失败原因 */
    private String lastError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
