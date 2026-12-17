package com.trademall.trade.infrastructure.rpc;

import com.trademall.api.payment.PaymentRpcService;
import com.trademall.api.payment.PaymentRefundTccAction;
import com.trademall.api.payment.dto.PaymentDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 支付域防腐层（ACL）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private PaymentRpcService paymentRpcService;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private PaymentRefundTccAction paymentRefundTccAction;

    public PaymentRefundTccAction refund() {
        return paymentRefundTccAction;
    }

    /** 订单详情聚合用：支付单查询，失败降级 null（页面不崩） */
    public PaymentDTO getByOrderNo(String orderNo) {
        try {
            return paymentRpcService.getByOrderNo(orderNo);
        } catch (Exception e) {
            log.warn("支付单查询降级 orderNo={}", orderNo, e);
            return null;
        }
    }
}
