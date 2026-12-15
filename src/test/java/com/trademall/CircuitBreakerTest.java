package com.trademall;

import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.limiter.CircuitBreaker;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 熔断器单元测试：
 *  - 连续失败达到阈值触发熔断，走 fallback
 *  - 业务异常不计入失败次数，直接上抛
 */
class CircuitBreakerTest {

    @Test
    void testTripAndFallback() {
        CircuitBreaker breaker = new CircuitBreaker("test", 3, 60_000, 1);
        AtomicInteger calls = new AtomicInteger();
        // 连续 3 次失败 -> 熔断打开
        for (int i = 0; i < 3; i++) {
            String r = breaker.run(() -> {
                calls.incrementAndGet();
                throw new RuntimeException("boom");
            }, () -> "fallback");
            assertEquals("fallback", r);
        }
        assertEquals("OPEN", breaker.stateDesc());
        // 熔断期间直接降级，不再调用受保护逻辑
        int callsBefore = calls.get();
        String r = breaker.run(() -> {
            calls.incrementAndGet();
            return "ok";
        }, () -> "fallback");
        assertEquals("fallback", r);
        assertEquals(callsBefore, calls.get());
    }

    @Test
    void testBizExceptionNotCounted() {
        CircuitBreaker breaker = new CircuitBreaker("test", 3, 60_000, 1);
        // 业务异常直接上抛，不触发熔断
        for (int i = 0; i < 10; i++) {
            assertThrows(BizException.class, () -> breaker.run(() -> {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }, () -> "fallback"));
        }
        assertEquals("CLOSED", breaker.stateDesc());
    }
}
