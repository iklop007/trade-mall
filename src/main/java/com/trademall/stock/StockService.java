package com.trademall.stock;

import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.product.entity.Stock;
import com.trademall.product.entity.StockLog;
import com.trademall.product.mapper.StockLogMapper;
import com.trademall.product.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 库存服务 —— 防超卖核心。
 *
 * 三层防护：
 *   1. Redis Lua 原子预扣（快路径，挡住绝大部分无效流量）
 *   2. DB 条件更新兜底（UPDATE ... WHERE available_stock >= ?，超卖的根本防线）
 *   3. 库存流水记账（每一次变更可追溯，支撑对账与审计）
 *
 * 一致性设计：
 *   - DB 是唯一数据源，Redis 仅作快路径缓存
 *   - Redis 故障自动降级为纯 DB（缓存降级，不影响正确性）
 *   - Redis 预扣成功但 DB 失败 → 立即补偿回滚 Redis
 *   - 回补/确认以 DB 影响行数为准：影响行数=0 说明已处理过（幂等），不再重复动 Redis
 *
 * 生产化差异：正式系统 Redis 与 DB 之间还会加 MQ 异步确认、定时对账
 * 兜底（见 docs/03-库存防超卖方案.md）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    private static final String STOCK_KEY_PREFIX = "stock:";

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> stockDeductScript;
    private final DefaultRedisScript<Long> stockReleaseScript;
    private final DefaultRedisScript<Long> stockConfirmScript;
    private final DefaultRedisScript<Long> stockRollbackScript;
    private final DefaultRedisScript<Long> stockRefundScript;
    private final StockMapper stockMapper;
    private final StockLogMapper stockLogMapper;

    public String stockKey(Long productId) {
        return STOCK_KEY_PREFIX + productId;
    }

    /** 启动预热：全量库存载入 Redis */
    public void warmupAll() {
        List<Stock> stocks = stockMapper.selectList(null);
        for (Stock s : stocks) {
            warmup(s.getProductId(), s);
        }
        log.info("库存预热完成，共 {} 个 SKU", stocks.size());
    }

    public void warmup(Long productId, Stock stock) {
        Map<String, String> hash = new HashMap<>();
        hash.put("available", String.valueOf(stock.getAvailableStock()));
        hash.put("locked", String.valueOf(stock.getLockedStock()));
        hash.put("total", String.valueOf(stock.getTotalStock()));
        redisTemplate.opsForHash().putAll(stockKey(productId), hash);
    }

    /** 惰性加载：Redis key 丢失时从 DB 恢复（应对缓存失效/重启） */
    private void lazyLoad(Long productId) {
        Stock stock = stockMapper.selectById(productId);
        if (stock != null) {
            warmup(productId, stock);
        }
    }

    /**
     * 预扣库存（下单时）：available -> locked
     * @Transactional：扣减与流水记账原子提交，杜绝"扣了库存没流水"（对账任务依赖流水兜底）
     */
    @org.springframework.transaction.annotation.Transactional
    public void preDeduct(Long productId, Integer qty, String orderNo, String bizDesc) {
        boolean redisDeducted = false;
        try {
            if (Boolean.FALSE.equals(redisTemplate.hasKey(stockKey(productId)))) {
                lazyLoad(productId);
            }
            Long r = redisTemplate.execute(stockDeductScript, List.of(stockKey(productId)), String.valueOf(qty));
            if (r != null && r == 0L) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }
            redisDeducted = r != null && r == 1L;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // Redis 故障：降级为纯 DB 扣减
            log.warn("库存缓存异常，降级为纯DB扣减 productId={}", productId, e);
        }
        int rows = stockMapper.deductAvailable(productId, qty);
        if (rows == 0) {
            // DB 兜底拦截（即使 Redis 判断有货，以 DB 为准）
            if (redisDeducted) {
                rollbackRedis(productId, qty);
            }
            throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
        }
        recordLog(productId, orderNo, Constants.StockChange.PRE_DEDUCT, qty, bizDesc);
    }

    /**
     * 确认扣减（支付成功）：locked 清零、total 减少
     * 影响行数=0 视为已处理（幂等），不重复动 Redis
     */
    @org.springframework.transaction.annotation.Transactional
    public void confirmDeduct(Long productId, Integer qty, String orderNo) {
        int rows = stockMapper.confirmLocked(productId, qty);
        if (rows == 0) {
            log.warn("库存确认扣减影响行数为0（可能重复消费） productId={} orderNo={}", productId, orderNo);
            return;
        }
        try {
            redisTemplate.execute(stockConfirmScript, List.of(stockKey(productId)), String.valueOf(qty));
        } catch (Exception e) {
            log.warn("库存缓存确认失败 productId={}", productId, e);
        }
        recordLog(productId, orderNo, Constants.StockChange.CONFIRM, qty, "支付成功确认扣减");
    }

    /**
     * 回补库存（关单/未发货退款）：locked -> available
     */
    @org.springframework.transaction.annotation.Transactional
    public void releaseDeduct(Long productId, Integer qty, String orderNo, String bizDesc) {
        int rows = stockMapper.releaseLocked(productId, qty);
        if (rows == 0) {
            log.warn("库存回补影响行数为0（可能重复回补） productId={} orderNo={}", productId, orderNo);
            return;
        }
        try {
            redisTemplate.execute(stockReleaseScript, List.of(stockKey(productId)), String.valueOf(qty));
        } catch (Exception e) {
            log.warn("库存缓存回补失败 productId={}", productId, e);
        }
        recordLog(productId, orderNo, Constants.StockChange.RELEASE, qty, bizDesc);
    }

    /**
     * 退款回补（已发货场景，库存已确认扣减）：直接增加 available
     */
    @org.springframework.transaction.annotation.Transactional
    public void refundRelease(Long productId, Integer qty, String orderNo) {
        stockMapper.refundRelease(productId, qty);
        try {
            redisTemplate.execute(stockRefundScript, List.of(stockKey(productId)), String.valueOf(qty));
        } catch (Exception e) {
            log.warn("库存缓存退款回补失败 productId={}", productId, e);
        }
        recordLog(productId, orderNo, Constants.StockChange.RELEASE, qty, "退款回补库存");
    }

    /** Redis 预扣补偿回滚（DB 扣减失败时调用） */
    private void rollbackRedis(Long productId, Integer qty) {
        try {
            redisTemplate.execute(stockRollbackScript, List.of(stockKey(productId)), String.valueOf(qty));
        } catch (Exception e) {
            log.error("Redis 预扣回滚失败，将由库存对账任务兜底 productId={}", productId, e);
        }
    }

    /** 查可售库存（Redis 优先，DB 兜底） */
    public Integer getAvailable(Long productId) {
        try {
            Object v = redisTemplate.opsForHash().get(stockKey(productId), "available");
            if (v != null) {
                return Integer.parseInt(v.toString());
            }
        } catch (Exception ignored) {
        }
        Stock stock = stockMapper.selectById(productId);
        return stock == null ? 0 : stock.getAvailableStock();
    }

    /** 记录库存流水（与业务同事务） */
    public void recordLog(Long productId, String orderNo, int changeType, int qty, String bizDesc) {
        Stock stock = stockMapper.selectById(productId);
        StockLog logRow = new StockLog();
        logRow.setProductId(productId);
        logRow.setOrderNo(orderNo);
        logRow.setChangeType(changeType);
        logRow.setChangeQty(qty);
        logRow.setAvailableAfter(stock == null ? 0 : stock.getAvailableStock());
        logRow.setBizDesc(bizDesc);
        stockLogMapper.insert(logRow);
    }
}
