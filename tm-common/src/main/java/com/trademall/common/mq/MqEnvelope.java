package com.trademall.common.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一消息信封：outbox 与 RocketMQ 消息体的统一结构。
 * eventId 取雪花 id（= t_outbox.id），跨服务聚合死信列表时可全局定位。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MqEnvelope {

    private String eventId;
    private String topic;
    private String bizKey;
    private String occurredAt;
    private String traceId;
    private Object payload;
}
