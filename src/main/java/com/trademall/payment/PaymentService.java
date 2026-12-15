package com.trademall.payment;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.order.OrderService;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.payment.entity.Payment;
import com.trademall.payment.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 支付服务：收银台下单 + 模拟支付。
 * 生产环境此处对接统一支付网关（渠道路由、超时重试、渠道降级切换）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentMapper paymentMapper;
    private final OrderService orderService;
    private final MockChannelGateway gateway;
    private final PaymentCallbackService callbackService;
    private final TaskScheduler taskScheduler;
    private final com.trademall.limiter.ChaosService chaosService;

    public static class PayResultVO {
        public String payNo;
        public String orderNo;
        public java.math.BigDecimal payAmount;
        public Integer status;
        public String payUrl;
        public String channelTradeNo;
    }

    /**
     * 收银台下单：创建支付单并获取支付页面地址
     */
    public PayResultVO pay(Long userId, String orderNo) {
        Order order = orderService.getByOrderNo(orderNo);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "订单不存在");
        }
        if (order.getStatus() != OrderStatus.WAIT_PAY) {
            throw new BizException(ResultCode.ORDER_STATUS_ERROR,
                    "订单当前状态[" + OrderStatus.desc(order.getStatus()) + "]不可支付");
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
        // 渠道收银台下单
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
     * 模拟用户完成支付（生产环境为渠道页面跳转后的付款动作）。
     * 渠道生成交易号并记账后，延迟 1 秒异步回调（模拟渠道通知，验证回调幂等）。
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
        // 模拟渠道异步回调（1 秒后）。
        // 金额篡改演练：回调金额按篡改后的账单金额（0.01）发送，验证资损防控拒付
        final BigDecimal callbackAmount = chaosService.isPaymentAmountTamper()
                ? new BigDecimal("0.01") : payment.getPayAmount();
        taskScheduler.schedule(() -> {
            try {
                String result = callbackService.handleCallback(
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
