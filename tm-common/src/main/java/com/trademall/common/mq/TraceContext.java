package com.trademall.common.mq;

import org.slf4j.MDC;

/**
 * MQ 消费端 traceId 上下文：从消息 user property 还原 MDC，日志与生产者链路衔接。
 */
public final class TraceContext {

    public static final String MDC_KEY = "traceId";

    private TraceContext() {
    }

    public static void restore(String traceId) {
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(MDC_KEY, traceId);
        }
    }

    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
