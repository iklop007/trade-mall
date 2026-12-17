package com.trademall.common.resilience;

import com.trademall.common.BizException;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * 简化版熔断器（教学演示用）：
 *   CLOSED -> 连续失败 N 次 -> OPEN（快速失败，直接走 fallback）
 *   OPEN -> 冷却 60s -> HALF_OPEN（放少量探测请求）
 *   HALF_OPEN -> 探测成功 -> CLOSED；探测失败 -> 重新 OPEN
 *
 * 业务异常（BizException）不计入失败次数 —— 熔断只针对技术故障。
 *
 * 生产化映射：正式环境使用 Sentinel / Resilience4j，
 * 熔断维度为慢调用比例 + 异常比例，支持半开状态探测与动态配置。
 */
@Slf4j
public class CircuitBreaker {

    private enum State { CLOSED, OPEN, HALF_OPEN }

    private final String name;
    /** 连续失败阈值 */
    private final int failureThreshold;
    /** OPEN 冷却时长（毫秒） */
    private final long openMillis;
    /** HALF_OPEN 最大探测请求数 */
    private final int halfOpenMaxCalls;

    private volatile State state = State.CLOSED;
    private final AtomicInteger failCount = new AtomicInteger(0);
    private final AtomicInteger halfOpenCalls = new AtomicInteger(0);
    private volatile long openedAt = 0L;

    public CircuitBreaker(String name) {
        this(name, 5, 60_000, 2);
    }

    public CircuitBreaker(String name, int failureThreshold, long openMillis, int halfOpenMaxCalls) {
        this.name = name;
        this.failureThreshold = failureThreshold;
        this.openMillis = openMillis;
        this.halfOpenMaxCalls = halfOpenMaxCalls;
    }

    /**
     * 执行受保护调用，熔断打开时直接返回 fallback。
     */
    public <T> T run(Supplier<T> supplier, Supplier<T> fallback) {
        if (state == State.OPEN) {
            if (System.currentTimeMillis() - openedAt > openMillis) {
                state = State.HALF_OPEN;
                halfOpenCalls.set(0);
                log.warn("[熔断器:{}] OPEN 冷却结束，进入 HALF_OPEN 探测", name);
            } else {
                log.warn("[熔断器:{}] 处于 OPEN 状态，直接降级", name);
                return fallback.get();
            }
        }
        if (state == State.HALF_OPEN && halfOpenCalls.getAndIncrement() >= halfOpenMaxCalls) {
            return fallback.get();
        }
        try {
            T result = supplier.get();
            onSuccess();
            return result;
        } catch (BizException e) {
            // 业务异常：正常业务拒绝，不算故障，直接上抛
            throw e;
        } catch (Exception e) {
            onFailure();
            return fallback.get();
        }
    }

    private void onSuccess() {
        state = State.CLOSED;
        failCount.set(0);
        halfOpenCalls.set(0);
    }

    private void onFailure() {
        if (state == State.HALF_OPEN) {
            trip();
            return;
        }
        if (failCount.incrementAndGet() >= failureThreshold) {
            trip();
        }
    }

    private void trip() {
        state = State.OPEN;
        openedAt = System.currentTimeMillis();
        log.warn("[熔断器:{}] 触发熔断，进入 OPEN 状态", name);
    }

    public String stateDesc() {
        return state.name();
    }
}
