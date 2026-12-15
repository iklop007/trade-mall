package com.trademall.outbox;

import com.trademall.outbox.entity.OutboxMessage;

/**
 * 消息消费者接口：按 topic 注册，由 {@link OutboxDispatcher} 派发。
 * 实现类必须保证消费幂等（消息至少投递一次，可能重复消费）。
 */
public interface OutboxConsumer {

    /** 订阅的主题 */
    String topic();

    /**
     * 消费消息。
     * 抛异常 = 消费失败，调度器将按指数退避重试，超过最大次数进入死信。
     */
    void consume(OutboxMessage message);
}
