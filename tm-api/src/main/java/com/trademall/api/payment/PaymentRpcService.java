package com.trademall.api.payment;

import com.trademall.api.payment.dto.PaymentDTO;

/**
 * 支付中心 RPC（跨服务只读；退款走 PaymentRefundTccAction）
 */
public interface PaymentRpcService {

    PaymentDTO getByOrderNo(String orderNo);

    PaymentDTO getByPayNo(String payNo);
}
