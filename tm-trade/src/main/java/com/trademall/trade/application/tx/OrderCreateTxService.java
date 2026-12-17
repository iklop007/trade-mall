package com.trademall.trade.application.tx;

import com.trademall.api.inventory.dto.StockItemDTO;
import com.trademall.trade.application.local.OrderCreateLocalService;
import com.trademall.trade.infrastructure.chaos.TradeChaosState;
import com.trademall.trade.infrastructure.rpc.InventoryFacade;
import com.trademall.trade.infrastructure.rpc.MarketingFacade;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * G1 下单全局事务（TM 在 tm-trade）：
 *   分支1 stockReserve（inventory TCC）：库存预扣（Redis 闸门 + 台账 RESERVED + DB 条件更新）
 *   分支2 couponLock（marketing TCC，有券才调）：用户券 1→2
 *   分支3 本地 AT：幂等表 + t_order + t_order_item + 事件流水
 * 任一分支失败 → TC 驱动 TCC cancel（释放库存/券）+ AT undo，整单无痕回滚。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCreateTxService {

    /** 下单指令（本地服务与事务服务共享） */
    public record PurchaseLine(Long productId, Integer quantity, BigDecimal price, String title, String image) {
    }

    public record OrderCreateCmd(String orderNo, Long userId, Integer source,
                                 Long userCouponId, BigDecimal totalAmount, BigDecimal discountAmount,
                                 BigDecimal payAmount, List<PurchaseLine> lines,
                                 String receiverName, String receiverPhone, String receiverAddress, String remark,
                                 String idempotencyBizType, String idempotencyBizKey) {
    }

    private final InventoryFacade inventoryFacade;
    private final MarketingFacade marketingFacade;
    private final OrderCreateLocalService orderCreateLocalService;
    private final TradeChaosState chaosState;

    @GlobalTransactional(name = "trade-create-order", rollbackFor = Exception.class, timeoutMills = 30000)
    public String createGlobal(OrderCreateCmd cmd) {
        // 分支1：库存预扣 TCC
        List<StockItemDTO> stockItems = cmd.lines().stream()
                .map(l -> new StockItemDTO(l.productId(), l.quantity()))
                .toList();
        inventoryFacade.reserve().reserve(null, cmd.orderNo(), stockItems, "下单预扣");
        // 分支2：优惠券锁定 TCC（有券才调）
        if (cmd.userCouponId() != null) {
            marketingFacade.couponLock().lock(null, cmd.userCouponId(), cmd.userId(),
                    cmd.orderNo(), cmd.totalAmount());
        }
        // 混沌演练：验证 G1 回滚（库存/券 cancel + AT undo）
        if (chaosState.isCreateFailAfterReserve()) {
            throw new RuntimeException("下单混沌演练注入失败（验证全局回滚）");
        }
        // 分支3：本地 AT 写
        orderCreateLocalService.persistOrder(cmd);
        return cmd.orderNo();
    }
}
