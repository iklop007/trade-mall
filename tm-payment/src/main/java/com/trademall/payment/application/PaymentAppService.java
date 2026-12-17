package com.trademall.payment.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.trademall.api.trade.dto.OrderBriefDTO;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.payment.domain.payment.Payment;
import com.trademall.payment.infrastructure.channel.MockChannelGateway;
import com.trademall.payment.infrastructure.persistence.mapper.PaymentMapper;
import com.trademall.payment.infrastructure.rpc.TradeFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 支付应用服务：收银台下单 + 模拟支付 + 查询。
 * 订单校验经交易域 RPC（跨服务库隔离），生产环境对接统一支付网关。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentAppService {

    private final PaymentMapper paymentMapper;
    private final TradeFacade tradeFacade;
    private final MockChannelGateway gateway;
    private final PaymentCallbackAppService callbackAppService;
    private final TaskScheduler taskScheduler;
    private final com.trademall.payment.infrastructure.chaos.PaymentChaosState chaosState;

    public static class PayResultVO {
        public String payNo;
        public String orderNo;
        public BigDecimal payAmount;
        public Integer status;
        public String payUrl;
        public String channelTradeNo;
    }

    /** 收银台下单：创建支付单并获取支付页面地址 */
    public PayResultVO pay(Long userId, String orderNo) {
        OrderBriefDTO order = tradeFacade.getOrderBrief(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "订单不存在");
        }
        if (order.getStatus() != 10) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR, "订单当前状态不可支付");
        }
        // 一单一支付单（唯一索引兜底）
        Payment payment = paymentMapper.selectOne(
                new QueryWrapper<Payment>().eq("order_no", orderNo));
        if (payment == null) {
            payment = new Payment();
            payment.setPayNo(IdWorker.getIdStr());
            payment.setOrderNo(orderNo);
            payment.setUserId(userId);
            payment.setChannel(MockChannelGateway.CHANNEL_MOCK);
            payment.setPayAmount(order.getPayAmount());
            payment.setStatus(Constants.PaymentStatus.WAIT_PAY);
            paymentMapper.insert(payment);
        } else if (payment.getStatus() == Constants.PaymentStatus.SUCCESS) {
            throw new BizException(ResultCode.PAY_ERROR, "订单已支付，请勿重复支付");
        } else if (payment.getStatus() == Constants.PaymentStatus.FAIL) {
            // 失败后重试：重置为待支付
            paymentMapper.markWaitPay(payment.getPayNo());
            payment.setStatus(Constants.PaymentStatus.WAIT_PAY);
        }
        try {
            String payUrl = gateway.createPayment(payment.getPayNo(), payment.getPayAmount());
            PayResultVO vo = new PayResultVO();
            vo.payNo = payment.getPayNo();
            vo.orderNo = orderNo;
            vo.payAmount = payment.getPayAmount();
            vo.status = payment.getStatus();
            vo.payUrl = payUrl;
            vo.channelTradeNo = payment.getChannelTradeNo();
            return vo;
        } catch (Exception e) {
            paymentMapper.markFail(payment.getPayNo());
            throw new BizException(ResultCode.PAY_ERROR, "支付渠道暂时不可用，请稍后重试");
        }
    }

    /**
     * 模拟用户完成支付：渠道记账后延迟 1 秒异步回调（模拟渠道通知，验证回调幂等）。
     * 金额篡改演练：回调金额按篡改后的账单金额（0.01）发送，验证资损防控拒付。
     */
    public Map<String, Object> mockPay(Long userId, String payNo) {
        Payment payment = paymentMapper.selectOne(new QueryWrapper<Payment>().eq("pay_no", payNo));
        if (payment == null || !payment.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "支付单不存在");
        }
        if (payment.getStatus() != Constants.PaymentStatus.WAIT_PAY) {
            throw new BizException(ResultCode.PAY_ERROR, "支付单状态不可支付");
        }
        final String channelTradeNo;
        try {
            channelTradeNo = gateway.executePay(payment.getPayNo(), payment.getOrderNo(), payment.getPayAmount());
        } catch (Exception e) {
            paymentMapper.markFail(payNo);
            throw new BizException(ResultCode.PAY_ERROR, "支付失败，请重试");
        }
        final BigDecimal callbackAmount = chaosState.isPaymentAmountTamper()
                ? new BigDecimal("0.01") : payment.getPayAmount();
        taskScheduler.schedule(() -> {
            try {
                String result = callbackAppService.handleCallback(
                        payNo, channelTradeNo, callbackAmount, "mock notify");
                log.info("模拟渠道回调完成 payNo={} result={}", payNo, result);
            } catch (Exception e) {
                log.error("模拟渠道回调异常 payNo={}", payNo, e);
            }
        }, Instant.now().plusSeconds(1));
        Map<String, Object> result = new HashMap<>();
        result.put("payNo", payNo);
        result.put("channelTradeNo", channelTradeNo);
        result.put("message", "支付请求已受理，渠道处理中...");
        return result;
    }

    public PayResultVO getByPayNo(Long userId, String payNo) {
        Payment payment = paymentMapper.selectOne(new QueryWrapper<Payment>().eq("pay_no", payNo));
        if (payment == null || !payment.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "支付单不存在");
        }
        PayResultVO vo = new PayResultVO();
        vo.payNo = payment.getPayNo();
        vo.orderNo = payment.getOrderNo();
        vo.payAmount = payment.getPayAmount();
        vo.status = payment.getStatus();
        vo.channelTradeNo = payment.getChannelTradeNo();
        return vo;
    }
}
