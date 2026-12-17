package com.trademall.trade.application.tx;

import com.trademall.trade.application.local.RefundLocalService;
import com.trademall.trade.infrastructure.rpc.InventoryFacade;
import com.trademall.trade.infrastructure.rpc.PaymentFacade;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * G3 退款审核全局事务（TM 在 tm-trade）：
 *   分支1 本地 AT：退款单 1→4 + 订单 70→80 + 流水
 *   分支2 paymentRefund（payment TCC）：支付单 2→4（记 refundNo）
 *   分支3 stockRestock（inventory TCC）：台账 CONFIRMED→RESTOCKED + available/total 回补
 * 任一分支失败 → 整体回滚（退款单回 1、订单回 70、支付/库存逆迁移），自动审核下轮重试。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundTxService {

    public record RefundApproveCmd(String refundNo, String orderNo, String payNo, BigDecimal amount, String remark) {
    }

    private final RefundLocalService refundLocalService;
    private final PaymentFacade paymentFacade;
    private final InventoryFacade inventoryFacade;

    @GlobalTransactional(name = "trade-refund-approve", rollbackFor = Exception.class, timeoutMills = 30000)
    public void approveGlobal(RefundApproveCmd cmd) {
        refundLocalService.markRefundSuccess(cmd.refundNo(), cmd.orderNo(), cmd.remark());
        paymentFacade.refund().refund(null, cmd.payNo(), cmd.refundNo(), cmd.amount());
        inventoryFacade.restock().restock(null, cmd.orderNo(), cmd.refundNo());
        log.info("退款全局事务完成 refundNo={} orderNo={}", cmd.refundNo(), cmd.orderNo());
    }
}
