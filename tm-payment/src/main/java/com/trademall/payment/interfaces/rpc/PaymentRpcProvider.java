package com.trademall.payment.interfaces.rpc;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.payment.PaymentRpcService;
import com.trademall.api.payment.dto.PaymentDTO;
import com.trademall.payment.domain.payment.Payment;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

/**
 * 支付中心 RPC（跨服务只读；退款走 PaymentRefundTccAction）
 */
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class PaymentRpcProvider implements PaymentRpcService {

    private final PaymentMapper paymentMapper;

    @Override
    public PaymentDTO getByOrderNo(String orderNo) {
        Payment p = paymentMapper.selectOne(new QueryWrapper<Payment>().eq("order_no", orderNo));
        return toDTO(p);
    }

    @Override
    public PaymentDTO getByPayNo(String payNo) {
        Payment p = paymentMapper.selectOne(new QueryWrapper<Payment>().eq("pay_no", payNo));
        return toDTO(p);
    }

    private PaymentDTO toDTO(Payment p) {
        if (p == null) {
            return null;
        }
        PaymentDTO dto = new PaymentDTO();
        dto.setId(p.getId());
        dto.setPayNo(p.getPayNo());
        dto.setOrderNo(p.getOrderNo());
        dto.setUserId(p.getUserId());
        dto.setChannel(p.getChannel());
        dto.setPayAmount(p.getPayAmount());
        dto.setStatus(p.getStatus());
        dto.setChannelTradeNo(p.getChannelTradeNo());
        dto.setPayTime(p.getPayTime());
        dto.setRefundTime(p.getRefundTime());
        dto.setRefundNo(p.getRefundNo());
        return dto;
    }
}
