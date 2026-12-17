package com.trademall.payment.interfaces.rpc;

import com.trademall.api.payment.PaymentRefundTccAction;
import com.trademall.common.BizException;
import com.trademall.payment.application.tcc.PaymentRefundAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;

import java.math.BigDecimal;

/**
 * 支付退款 TCC 资源（G3 退款审核通过）。confirm 业务空操作（fence 保证幂等）。
 */
@LocalTCC
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class PaymentRefundTccActionProvider implements PaymentRefundTccAction {

    private final PaymentRefundAppService paymentRefundAppService;

    @Override
    public boolean refund(BusinessActionContext ctx,
                          @BusinessActionContextParameter(paramName = "payNo") String payNo,
                          @BusinessActionContextParameter(paramName = "refundNo") String refundNo,
                          BigDecimal amount) throws BizException {
        return paymentRefundAppService.refund(payNo, refundNo, amount);
    }

    @Override
    public boolean commit(BusinessActionContext ctx) {
        return true;
    }

    @Override
    public boolean cancel(BusinessActionContext ctx) {
        String payNo = (String) ctx.getActionContext("payNo");
        String refundNo = (String) ctx.getActionContext("refundNo");
        return paymentRefundAppService.cancel(payNo, refundNo);
    }
}
