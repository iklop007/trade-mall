package com.trademall.outbox.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 本地消息表（Transactional Outbox）：
 * 与业务数据在同一事务写入，派发线程轮询投递，
 * "业务成功则消息必达"，是跨领域最终一致性的核心。
 */
@Data
@TableName("t_outbox")
public class OutboxMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String topic;

    /** 业务唯一键：唯一索引兜底消息防重 */
    private String bizKey;

    /** 消息体 JSON */
    private String payload;

    /** 0待发送 1发送中 2已消费 3死信 */
    private Integer status;

    private Integer retryCount;

    private Integer maxRetry;

    private LocalDateTime nextRetryTime;

    private String lastError;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
