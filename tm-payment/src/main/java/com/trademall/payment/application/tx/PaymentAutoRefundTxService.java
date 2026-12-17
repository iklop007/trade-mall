package com.trademall.payment.application.tx;

import com.trademall.api.trade.dto.AutoRefundCmd;
import com.trademall.payment.application.local.PaymentLocalService;
import com.trademall.payment.infrastructure.rpc.TradeFacade;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * G2b 自动退款全局事务（支付成功但订单已关闭，资损兜底）：
 *   分支1 本地 AT：回调日志 + 支付单 1→2→4（记录 refundNo）
 *   分支2 trade AT：插入成功态退款单（refundNo 唯一键幂等）
 * 订单保持 60 不变；库存由 ORDER_CLOSED 消息释放，此处不碰（避免重复回补）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentAutoRefundTxService {

    private final PaymentLocalService paymentLocalService;
    private final TradeFacade tradeFacade;

    @GlobalTransactional(name = "payment-auto-refund", rollbackFor = Exception.class, timeoutMills = 30000)
    public void autoRefundGlobal(PaymentLocalService.AcceptCmd cmd, String refundNo) {
        paymentLocalService.recordAcceptedAndRefund(cmd, refundNo);
        AutoRefundCmd refundCmd = new AutoRefundCmd(cmd.orderNo(), cmd.payNo(), refundNo,
                cmd.payAmount(), "支付成功但订单已关闭，系统自动退款");
        tradeFacade.trade().createAutoRefund(refundCmd);
        log.info("关单自动退款完成 orderNo={} payNo={} refundNo={}", cmd.orderNo(), cmd.payNo(), refundNo);
    }
}
