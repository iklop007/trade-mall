package com.trademall.inventory.application.tcc;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 库存确认扣减 TCC 业务逻辑（G2 支付回调入账）：
 * try 台账 RESERVED→CONFIRMED + 库存 locked→已售；cancel 逆迁移（CONFIRMED→RESERVED）。
 * 与 G1 的 stockReserve 是两个独立全局事务的分支，靠台账 orderNo 唯一键衔接。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockConfirmAppService {

    private final StockMapper stockMapper;
    private final StockLogMapper stockLogMapper;
    private final StockReservationRepository reservationRepository;
    private final RedisStockCacheAdapter cacheAdapter;

    @Transactional(rollbackFor = Exception.class)
    public boolean confirm(String orderNo) {
        List<StockReservation> rows = reservationRepository.listByOrderNo(orderNo);
        if (rows.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "库存预占不存在");
        }
        for (StockReservation res : rows) {
            if (res.getStatus() == Constants.StockReservationStatus.CONFIRMED) {
                continue; // 幂等：已确认
            }
            if (reservationRepository.casConfirm(res.getId()) == 0) {
                throw new BizException(ResultCode.ORDER_STATUS_ERROR, "库存预占状态不允许确认");
            }
            int affected = stockMapper.confirmLocked(res.getProductId(), res.getQuantity());
            if (affected == 0) {
                throw new BizException(ResultCode.STOCK_NOT_ENOUGH, "确认扣减失败");
            }
            recordLog(res.getProductId(), orderNo, Constants.StockChange.CONFIRM, res.getQuantity(), "支付成功确认扣减");
            cacheAdapter.confirm(res.getProductId(), res.getQuantity());
            cacheAdapter.compensateOnRollback(
                    () -> cacheAdapter.confirmCancel(res.getProductId(), res.getQuantity()));
        }
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(String orderNo) {
        List<StockReservation> rows = reservationRepository.listByOrderNo(orderNo);
        for (StockReservation res : rows) {
            if (res.getStatus() != Constants.StockReservationStatus.CONFIRMED) {
                log.warn("确认回退跳过（非 CONFIRMED 状态） orderNo={} productId={} status={}",
                        orderNo, res.getProductId(), res.getStatus());
                continue;
            }
            if (reservationRepository.casRevertToReserved(res.getId()) == 0) {
                continue; // 并发已处理
            }
            stockMapper.restoreConfirmed(res.getProductId(), res.getQuantity());
            recordLog(res.getProductId(), orderNo, Constants.StockChange.CONFIRM_CANCEL, res.getQuantity(),
                    "支付入账回滚，恢复预扣");
            cacheAdapter.confirmCancel(res.getProductId(), res.getQuantity());
            cacheAdapter.compensateOnRollback(
                    () -> cacheAdapter.confirm(res.getProductId(), res.getQuantity()));
        }
        return true;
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
