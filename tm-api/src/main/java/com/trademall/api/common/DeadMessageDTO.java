package com.trademall.api.common;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 死信消息 DTO（跨服务 outbox 死信聚合，字段与 OutboxMessage 对齐）
 */
@Data
public class DeadMessageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String topic;
    private String bizKey;
    private String payload;
    private Integer status;
    private Integer retryCount;
    private Integer maxRetry;
    private LocalDateTime nextRetryTime;
    private String lastError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
