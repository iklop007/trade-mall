package com.trademall.trade.application.tx;

import com.trademall.trade.application.local.OrderCreateLocalService;
import com.trademall.trade.application.tx.OrderCreateTxService.OrderCreateCmd;
import com.trademall.trade.infrastructure.rpc.InventoryFacade;
import com.trademall.trade.infrastructure.rpc.MarketingFacade;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * G4 秒杀异步建单全局事务（TM 在 tm-trade，SECKILL_ORDER_CREATE 消费触发）：
 *   分支1 stockReserve（inventory TCC）：商品库存预扣
 *   分支2 bindOrder（marketing AT 分支）：秒杀记录绑订单号 + DB 兜底销量（stock_sold<stock_total）
 *   分支3 本地 AT：幂等表 + 秒杀订单（source=2）+ 明细 + 流水
 * 旧 SeckillOrderCreateConsumer 的 catch 补偿（Redis INCR + releaseDeduct + rethrow）整体删除：
 * 回滚由 TC 驱动（TCC cancel + AT undo + fence 幂等），Redis 由营销侧 afterCompletion 补偿 + 定时重刷。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderCreateTxService {

    private final InventoryFacade inventoryFacade;
    private final MarketingFacade marketingFacade;
    private final OrderCreateLocalService orderCreateLocalService;

    @GlobalTransactional(name = "trade-seckill-order", rollbackFor = Exception.class, timeoutMills = 30000)
    public String createGlobal(OrderCreateCmd cmd, Long activityId) {
        // 分支1：库存预扣 TCC
        var stockItems = cmd.lines().stream()
                .map(l -> new com.trademall.api.inventory.dto.StockItemDTO(l.productId(), l.quantity()))
                .toList();
        inventoryFacade.reserve().reserve(null, cmd.orderNo(), stockItems, "秒杀下单预扣");
        // 分支2：营销 AT 分支（绑订单号 + 销量兜底）
        marketingFacade.seckill().bindOrder(activityId, cmd.userId(), cmd.orderNo());
        // 分支3：本地 AT 写
        orderCreateLocalService.persistOrder(cmd);
        log.info("秒杀订单创建完成 orderNo={} activityId={}", cmd.orderNo(), activityId);
        return cmd.orderNo();
    }
}
