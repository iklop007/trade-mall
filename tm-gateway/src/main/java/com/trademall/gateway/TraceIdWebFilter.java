package com.trademall.gateway;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 网关 traceId 过滤器（WebFlux）：生成/透传 X-Trace-Id，写入响应头，
 * 下游服务 TraceIdFilter 会继续透传，形成全链路日志。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdWebFilter implements WebFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String traceId = exchange.getRequest().getHeaders().getFirst("X-Trace-Id");
        if (traceId == null || traceId.isBlank()) {
            traceId = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        final String id = traceId;
        MDC.put("traceId", id);
        exchange.getResponse().getHeaders().set("X-Trace-Id", id);
        return chain.filter(exchange).doFinally(signalType -> MDC.clear());
    }
}
