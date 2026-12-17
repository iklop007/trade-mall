package com.trademall.inventory.infrastructure.cache;

import com.trademall.inventory.domain.Stock;
import com.trademall.inventory.domain.StockCachePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Redis 库存缓存适配器（实现 StockCachePort）。
 *
 * 与 DB 双写融合规则：
 *  - DB 是唯一事实源；Redis hash 只作前置闸门与读缓存
 *  - DB 变更成功后才执行对应 Lua；任何 Redis 异常吞掉 + warn，不影响 DB 事务
 *  - 事务未提交时自动补偿逆转 Redis（afterCompletion），缓存失真由 StockCacheResyncJob 兜底
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStockCacheAdapter implements StockCachePort {

    private static final String KEY_PREFIX = "stock:";

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> stockDeductScript;
    private final DefaultRedisScript<Long> stockReleaseScript;
    private final DefaultRedisScript<Long> stockConfirmScript;
    private final DefaultRedisScript<Long> stockRollbackScript;
    private final DefaultRedisScript<Long> stockRefundScript;
    private final DefaultRedisScript<Long> stockConfirmCancelScript;
    private final DefaultRedisScript<Long> stockRestockCancelScript;

    private String key(Long productId) {
        return KEY_PREFIX + productId;
    }

    @Override
    public int deductGate(Long productId, int qty) {
        try {
            Long r = redisTemplate.execute(stockDeductScript, List.of(key(productId)), String.valueOf(qty));
            return r == null ? 0 : r.intValue();
        } catch (Exception e) {
            // Redis 故障：降级为纯 DB 扣减（-1 视为 key 不存在，交由调用方懒加载后重试）
            log.warn("库存缓存异常，降级为纯DB扣减 productId={}", productId, e);
            return -1;
        }
    }

    @Override
    public void release(Long productId, int qty) {
        executeSafely(stockReleaseScript, productId, qty, "回补");
    }

    @Override
    public void confirm(Long productId, int qty) {
        executeSafely(stockConfirmScript, productId, qty, "确认");
    }

    @Override
    public void refund(Long productId, int qty) {
        executeSafely(stockRefundScript, productId, qty, "退款回补");
    }

    @Override
    public void confirmCancel(Long productId, int qty) {
        executeSafely(stockConfirmCancelScript, productId, qty, "确认回退");
    }

    @Override
    public void restockCancel(Long productId, int qty) {
        executeSafely(stockRestockCancelScript, productId, qty, "退款回补回退");
    }

    /** 预扣闸门补偿（事务回滚时逆转 Redis 预扣）：仅当 Redis 侧确实扣过才调用 */
    public void rollbackGate(Long productId, int qty) {
        executeSafely(stockRollbackScript, productId, qty, "预扣回滚");
    }

    private void executeSafely(DefaultRedisScript<Long> script, Long productId, int qty, String op) {
        try {
            redisTemplate.execute(script, List.of(key(productId)), String.valueOf(qty));
        } catch (Exception e) {
            log.warn("库存缓存{}失败（resync 任务兜底） productId={}", op, productId, e);
        }
    }

    @Override
    public Integer getAvailable(Long productId) {
        try {
            Object v = redisTemplate.opsForHash().get(key(productId), "available");
            if (v != null) {
                return Integer.parseInt(v.toString());
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    @Override
    public boolean exists(Long productId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key(productId)));
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void warmup(Stock stock) {
        Map<String, String> hash = new HashMap<>();
        hash.put("available", String.valueOf(stock.getAvailableStock()));
        hash.put("locked", String.valueOf(stock.getLockedStock()));
        hash.put("total", String.valueOf(stock.getTotalStock()));
        try {
            redisTemplate.opsForHash().putAll(key(stock.getProductId()), hash);
        } catch (Exception e) {
            log.warn("库存预热失败 productId={}", stock.getProductId(), e);
        }
    }

    @Override
    public void warmupAll() {
        throw new UnsupportedOperationException("全量预热由 StockWarmupRunner 驱动（需 DB 数据）");
    }

    @Override
    public void compensateOnRollback(Runnable inverse) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 无事务上下文：不注册补偿（DB 已提交，Redis 与 DB 一致）
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    try {
                        inverse.run();
                    } catch (Exception e) {
                        log.error("Redis 事务补偿执行失败（resync 任务兜底）", e);
                    }
                }
            }
        });
    }
}
