package com.trademall.payment.interfaces.rest;

import com.trademall.common.Result;
import com.trademall.common.web.UserContext;
import com.trademall.payment.application.PaymentAppService;
import com.trademall.payment.application.PaymentCallbackAppService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentAppService paymentAppService;
    private final PaymentCallbackAppService callbackAppService;

    public record PayRequest(String orderNo) {
    }

    public record MockNotifyRequest(String payNo, String channelTradeNo, BigDecimal amount) {
    }

    /** 收银台下单 */
    @PostMapping("/pay")
    public Result<PaymentAppService.PayResultVO> pay(@RequestBody PayRequest request) {
        return Result.ok(paymentAppService.pay(UserContext.getUserId(), request.orderNo()));
    }

    /** 模拟用户付款（生产环境为渠道页面内动作） */
    @PostMapping("/mock/pay/{payNo}")
    public Result<Map<String, Object>> mockPay(@PathVariable String payNo) {
        return Result.ok(paymentAppService.mockPay(UserContext.getUserId(), payNo));
    }

    /** 渠道异步回调入口（模拟）。生产环境需验签 + 幂等 + 金额校验。 */
    @PostMapping("/mock/notify")
    public Result<String> mockNotify(@RequestBody MockNotifyRequest request) {
        String result = callbackAppService.handleCallback(
                request.payNo(), request.channelTradeNo(), request.amount(), "manual mock notify");
        return Result.ok(result);
    }

    /** 支付单查询（前端轮询支付结果） */
    @GetMapping("/{payNo}")
    public Result<PaymentAppService.PayResultVO> get(@PathVariable String payNo) {
        return Result.ok(paymentAppService.getByPayNo(UserContext.getUserId(), payNo));
    }
}
