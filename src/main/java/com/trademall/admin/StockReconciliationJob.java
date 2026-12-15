package com.trademall.admin;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.Constants;
import com.trademall.order.entity.Order;
import com.trademall.order.mapper.OrderMapper;
import com.trademall.product.entity.StockLog;
import com.trademall.product.mapper.StockLogMapper;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存对账兜底任务（数据一致性最后防线）：
 * 扫描 1 小时前的"预扣"流水，若对应订单不存在（进程在预扣后、建单前崩溃等
 * 极端场景），自动回补库存，防止库存被永久锁定。
 * 生产环境为小时级库存对账 + 告警（见 docs/03-库存防超卖方案.md）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockReconciliationJob {

    private final StockLogMapper stockLogMapper;
    private final OrderMapper orderMapper;
    private final StockService stockService;

    @Scheduled(fixedDelay = 60_000)
    public void reconcile() {
        LocalDateTime deadline = LocalDateTime.now().minusHours(1);
        List<StockLog> logs = stockLogMapper.selectList(new QueryWrapper<StockLog>()
                .eq("change_type", Constants.StockChange.PRE_DEDUCT)
                .ne("order_no", "")
                .le("created_at", deadline)
                .last("LIMIT 100"));
        int released = 0;
        for (StockLog logRow : logs) {
            Order order = orderMapper.selectOne(new QueryWrapper<Order>()
                    .eq("order_no", logRow.getOrderNo()));
            if (order != null) {
                continue; // 订单存在（待支付/已支付等），预扣有效
            }
            try {
                stockService.releaseDeduct(logRow.getProductId(), logRow.getChangeQty(),
                        logRow.getOrderNo(), "库存对账兜底回补");
                released++;
                log.warn("库存对账兜底回补 productId={} qty={} orderNo={}",
                        logRow.getProductId(), logRow.getChangeQty(), logRow.getOrderNo());
            } catch (Exception e) {
                log.error("库存对账回补失败 productId={}", logRow.getProductId(), e);
            }
        }
        if (released > 0) {
            log.info("库存对账完成，兜底回补 {} 笔", released);
        }
    }
}
