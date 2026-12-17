package com.trademall.inventory.application.tcc;

import com.trademall.api.inventory.dto.StockItemDTO;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.inventory.domain.Stock;
import com.trademall.inventory.domain.StockLog;
import com.trademall.inventory.domain.StockReservation;
import com.trademall.inventory.domain.StockReservationRepository;
import com.trademall.inventory.infrastructure.cache.RedisStockCacheAdapter;
import com.trademall.inventory.infrastructure.persistence.mapper.StockLogMapper;
import com.trademall.inventory.infrastructure.persistence.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 库存预扣 TCC 业务逻辑（G1 下单 / G4 秒杀建单）：
 * try 预扣（Redis 闸门 + 台账 RESERVED + DB 条件更新 + 流水，同一本地事务），
 * cancel 回补释放。confirm 为业务空操作（fence 保证幂等）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockReserveAppService {

    private final StockMapper stockMapper;
    private final StockLogMapper stockLogMapper;
    private final StockReservationRepository reservationRepository;
    private final RedisStockCacheAdapter cacheAdapter;

    @Transactional(rollbackFor = Exception.class)
    public boolean reserve(String orderNo, List<StockItemDTO> items, String bizDesc) {
        // 1. Redis 前置闸门：key 缺失懒加载重试；不足快速拒绝；Redis 故障降级纯 DB
        List<Long[]> gatePassed = new ArrayList<>();
        for (StockItemDTO item : items) {
            int r = deductGateWithRetry(item.getProductId(), item.getQuantity());
            if (r == 0) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }
            if (r == 1) {
                Long productId = item.getProductId();
                Integer qty = item.getQuantity();
                gatePassed.add(new Long[]{productId, qty.longValue()});
                // 事务未提交时逆转 Redis 闸门（本地事务回滚 → 库存不能被 Redis 侧多扣）
                cacheAdapter.compensateOnRollback(() -> cacheAdapter.rollbackGate(productId, qty));
            }
        }
        // 2. 台账 + DB 条件更新（根本防线）
        for (StockItemDTO item : items) {
            insertReservation(orderNo, item, bizDesc);
            int rows = stockMapper.deductAvailable(item.getProductId(), item.getQuantity());
            if (rows == 0) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH);
            }
            recordLog(item.getProductId(), orderNo, Constants.StockChange.PRE_DEDUCT, item.getQuantity(), bizDesc);
        }
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(String orderNo) {
        List<StockReservation> rows = reservationRepository.listByOrderNo(orderNo);
        for (StockReservation res : rows) {
            if (res.getStatus() != Constants.StockReservationStatus.RESERVED) {
                log.warn("预扣回滚跳过（非 RESERVED 状态） orderNo={} productId={} status={}",
                        orderNo, res.getProductId(), res.getStatus());
                continue;
            }
            if (reservationRepository.casCancel(res.getId()) == 0) {
                continue; // 并发已处理
            }
            int affected = stockMapper.releaseLocked(res.getProductId(), res.getQuantity());
            if (affected == 0) {
                log.error("库存回补影响行数为0（数据异常，待人工核查） productId={}", res.getProductId());
                continue;
            }
            recordLog(res.getProductId(), orderNo, Constants.StockChange.RELEASE, res.getQuantity(), "下单事务回滚，释放预扣");
            cacheAdapter.release(res.getProductId(), res.getQuantity());
            cacheAdapter.compensateOnRollback(
                    () -> cacheAdapter.rollbackGate(res.getProductId(), res.getQuantity()));
        }
        return true;
    }

    /** Redis 闸门：-1（key 缺失）懒加载重试一次；仍 -1 视为 Redis 故障（降级纯 DB） */
    private int deductGateWithRetry(Long productId, Integer qty) {
        int r = cacheAdapter.deductGate(productId, qty);
        if (r == -1) {
            lazyLoad(productId);
            r = cacheAdapter.deductGate(productId, qty);
        }
        return r;
    }

    private void lazyLoad(Long productId) {
        Stock stock = stockMapper.selectById(productId);
        if (stock != null) {
            cacheAdapter.warmup(stock);
        }
    }

    /** 台账插入：唯一键 (order_no, product_id) 幂等——重复消息/G4 重试时同单同品只预扣一次 */
    private void insertReservation(String orderNo, StockItemDTO item, String bizDesc) {
        StockReservation res = new StockReservation();
        res.setOrderNo(orderNo);
        res.setProductId(item.getProductId());
        res.setQuantity(item.getQuantity());
        res.setStatus(Constants.StockReservationStatus.RESERVED);
        res.setBizDesc(bizDesc);
        try {
            reservationRepository.insert(res);
        } catch (DuplicateKeyException e) {
            StockReservation existing = reservationRepository.listByOrderNo(orderNo).stream()
                    .filter(r -> r.getProductId().equals(item.getProductId()))
                    .findFirst().orElse(null);
            if (existing != null && existing.getStatus() == Constants.StockReservationStatus.RESERVED) {
                log.info("台账已存在，幂等跳过 orderNo={} productId={}", orderNo, item.getProductId());
                return;
            }
            throw e;
        }
    }

    private void recordLog(Long productId, String orderNo, int changeType, int qty, String bizDesc) {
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
