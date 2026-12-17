package com.trademall.api.payment;

import com.trademall.common.BizException;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;
import org.apache.seata.rm.tcc.api.TwoPhaseBusinessAction;

import java.math.BigDecimal;

/**
 * 支付退款 TCC 资源（G3 退款审核通过）：
 * try 支付单 SUCCESS→REFUNDED（记录 refundNo），cancel 逆迁移（REFUNDED→SUCCESS）。
 * 注意 G2b（关单自动退款）不走本 TCC——在 payment 本地 AT 事务内完成。
 */
@LocalTCC
public interface PaymentRefundTccAction {

    @TwoPhaseBusinessAction(name = "paymentRefund", commitMethod = "commit", rollbackMethod = "cancel", useTCCFence = true)
    boolean refund(BusinessActionContext ctx,
                   @BusinessActionContextParameter(paramName = "payNo") String payNo,
                   @BusinessActionContextParameter(paramName = "refundNo") String refundNo,
                   BigDecimal amount) throws BizException;

    boolean commit(BusinessActionContext ctx);

    boolean cancel(BusinessActionContext ctx);
}
