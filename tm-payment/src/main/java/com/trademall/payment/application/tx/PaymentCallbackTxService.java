package com.trademall.payment.application.tx;

import com.trademall.api.trade.dto.MarkPaidResult;
import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.payment.application.local.PaymentLocalService;
import com.trademall.payment.infrastructure.chaos.PaymentChaosState;
import com.trademall.payment.infrastructure.rpc.InventoryFacade;
import com.trademall.payment.infrastructure.rpc.MarketingFacade;
import com.trademall.payment.infrastructure.rpc.TradeFacade;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * G2 支付回调入账全局事务（TM 在 tm-payment）：
 *   分支1 本地 AT：回调日志 + 支付单 1→2
 *   分支2 trade AT（Dubbo，XID 透传）：订单 10→20 + 事件流水
 *   分支3 stockConfirm（inventory TCC）：台账 RESERVED→CONFIRMED + locked→已售
 *   分支4 couponUse（marketing TCC）：用户券 LOCKED→USED（无券 no-op）
 *   分支5 本地 AT：PAY_SUCCESS 消息（outbox 与支付结果同事务）
 * 任一失败 → TC 回滚：payment/trade undo、库存确认与券核销 TCC cancel，回到 G1 终态，
 * 渠道重试可安全重放。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentCallbackTxService {

    private final PaymentLocalService paymentLocalService;
    private final TradeFacade tradeFacade;
    private final InventoryFacade inventoryFacade;
    private final MarketingFacade marketingFacade;
    private final PaymentChaosState chaosState;

    @GlobalTransactional(name = "payment-callback-accept", rollbackFor = Exception.class, timeoutMills = 30000)
    public MarkPaidResult handleGlobal(PaymentLocalService.AcceptCmd cmd) {
        // 分支1：回调日志 + 支付单 1→2
        paymentLocalService.recordAccepted(cmd);
        // 分支2：订单 10→20（AT）
        MarkPaidResult result = tradeFacade.trade().markOrderPaid(cmd.orderNo(), cmd.payNo());
        if (result.getOutcome() == MarkPaidResult.OUTCOME_ORDER_CLOSED) {
            throw new OrderClosedSignal(result);
        }
        if (result.getOutcome() == MarkPaidResult.OUTCOME_NOT_FOUND) {
            throw new BizException(ResultCode.PAY_ERROR, "订单不存在");
        }
        if (result.getOutcome() == MarkPaidResult.OUTCOME_PAID_OK) {
            // 分支3：库存确认扣减（TCC）
            inventoryFacade.confirm().confirm(null, cmd.orderNo());
            // 分支4：优惠券核销（TCC，无券 no-op）
            marketingFacade.couponUse().use(null, cmd.orderNo());
        }
        // 混沌演练：验证 G2 回滚（确认/核销之后注入失败）
        if (chaosState.isCallbackFailAfterConfirm()) {
            throw new RuntimeException("支付回调混沌演练注入失败（验证全局回滚）");
        }
        // 分支5：PAY_SUCCESS 消息（与支付结果同全局事务）
        paymentLocalService.publishPaySuccess(cmd.payNo(), cmd.orderNo(), cmd.userId(), cmd.payAmount());
        log.info("支付入账成功 payNo={} orderNo={} amount={}", cmd.payNo(), cmd.orderNo(), cmd.payAmount());
        return result;
    }
}
