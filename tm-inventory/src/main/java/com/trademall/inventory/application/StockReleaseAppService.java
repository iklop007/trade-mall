package com.trademall.inventory.application;

import com.trademall.common.Constants;
import com.trademall.inventory.domain.Stock;
import com.trademall.inventory.domain.StockLog;
import com.trademall.inventory.domain.StockReservation;
import com.trademall.inventory.domain.StockReservationRepository;
import com.trademall.inventory.infrastructure.cache.RedisStockCacheAdapter;
import com.trademall.inventory.infrastructure.persistence.mapper.StockLogMapper;
import com.trademall.inventory.infrastructure.persistence.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 关单释放库存（ORDER_CLOSED 消费 / 对账兜底）：
 * 台账 RESERVED→RELEASED 条件迁移 + locked→available 回补，幂等。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockReleaseAppService {

    private final StockMapper stockMapper;
    private final StockLogMapper stockLogMapper;
    private final StockReservationRepository reservationRepository;
    private final RedisStockCacheAdapter cacheAdapter;

    @Transactional(rollbackFor = Exception.class)
    public int releaseByOrder(String orderNo, String reason) {
        List<StockReservation> rows = reservationRepository.listByOrderNo(orderNo);
        int released = 0;
        for (StockReservation res : rows) {
            if (res.getStatus() != Constants.StockReservationStatus.RESERVED) {
                if (res.getStatus() == Constants.StockReservationStatus.CONFIRMED) {
                    log.warn("订单已确认扣减却收到关单释放（异常消息，跳过） orderNo={} productId={}",
                            orderNo, res.getProductId());
                }
                continue;
            }
            if (reservationRepository.casRelease(res.getId()) == 0) {
                continue; // 并发已处理
            }
            int affected = stockMapper.releaseLocked(res.getProductId(), res.getQuantity());
            if (affected == 0) {
                log.error("库存回补影响行数为0（数据异常，待人工核查） productId={}", res.getProductId());
                continue;
            }
            recordLog(res.getProductId(), orderNo, Constants.StockChange.RELEASE, res.getQuantity(), reason);
            cacheAdapter.release(res.getProductId(), res.getQuantity());
            cacheAdapter.compensateOnRollback(
                    () -> cacheAdapter.rollbackGate(res.getProductId(), res.getQuantity()));
            released++;
        }
        if (released > 0) {
            log.info("关单释放库存完成 orderNo={} 明细数={}", orderNo, released);
        }
        return released;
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
