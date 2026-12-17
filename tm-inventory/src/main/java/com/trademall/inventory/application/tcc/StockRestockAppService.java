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
 * 库存退款回补 TCC 业务逻辑（G3 退款审核通过）：
 * try 台账 CONFIRMED→RESTOCKED + available/total 回补；cancel 逆迁移（RESTOCKED→CONFIRMED）。
 * 修复旧单体隐患：退款回补不再区分是否发货（一律 available+total 回补，
 * 避免"已确认扣减后退款却走 releaseLocked 串单/少回补"）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockRestockAppService {

    private final StockMapper stockMapper;
    private final StockLogMapper stockLogMapper;
    private final StockReservationRepository reservationRepository;
    private final RedisStockCacheAdapter cacheAdapter;

    @Transactional(rollbackFor = Exception.class)
    public boolean restock(String orderNo, String refundNo) {
        List<StockReservation> rows = reservationRepository.listByOrderNo(orderNo);
        if (rows.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "库存预占不存在");
        }
        // 先全量校验：必须全部已确认（部分确认/部分预扣说明上游状态异常，让自动审核下轮重试）
        for (StockReservation res : rows) {
            if (res.getStatus() != Constants.StockReservationStatus.CONFIRMED) {
                throw new BizException(ResultCode.BIZ_ERROR, "库存尚未确认扣减，无法退款回补");
            }
        }
        for (StockReservation res : rows) {
            if (reservationRepository.casRestock(res.getId()) == 0) {
                throw new BizException(ResultCode.ORDER_STATUS_ERROR, "库存状态不允许退款回补");
            }
            stockMapper.refundRelease(res.getProductId(), res.getQuantity());
            recordLog(res.getProductId(), orderNo, Constants.StockChange.RELEASE, res.getQuantity(),
                    "退款回补库存（refundNo=" + refundNo + "）");
            cacheAdapter.refund(res.getProductId(), res.getQuantity());
            cacheAdapter.compensateOnRollback(
                    () -> cacheAdapter.restockCancel(res.getProductId(), res.getQuantity()));
        }
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(String orderNo) {
        List<StockReservation> rows = reservationRepository.listByOrderNo(orderNo);
        for (StockReservation res : rows) {
            if (res.getStatus() != Constants.StockReservationStatus.RESTOCKED) {
                log.warn("退款回补回退跳过（非 RESTOCKED 状态） orderNo={} productId={} status={}",
                        orderNo, res.getProductId(), res.getStatus());
                continue;
            }
            if (reservationRepository.casRevertToConfirmed(res.getId()) == 0) {
                continue; // 并发已处理
            }
            int affected = stockMapper.revertRestocked(res.getProductId(), res.getQuantity());
            if (affected == 0) {
                log.error("退款回补回退失败（available 不足，待人工核查） productId={}", res.getProductId());
                continue;
            }
            recordLog(res.getProductId(), orderNo, Constants.StockChange.RESTOCK_CANCEL, res.getQuantity(),
                    "退款事务回滚，恢复已售");
            cacheAdapter.restockCancel(res.getProductId(), res.getQuantity());
            cacheAdapter.compensateOnRollback(
                    () -> cacheAdapter.refund(res.getProductId(), res.getQuantity()));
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
