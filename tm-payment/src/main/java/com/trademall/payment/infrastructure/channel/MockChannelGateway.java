package com.trademall.payment.infrastructure.channel;

import com.trademall.payment.domain.recon.ChannelBill;
import com.trademall.payment.infrastructure.chaos.PaymentChaosState;
import com.trademall.payment.infrastructure.persistence.mapper.ChannelBillMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 模拟支付渠道网关：
 * 生产环境为对接微信/支付宝/银联的统一支付网关（渠道路由、加签验签、超时重试），
 * 此处模拟收银台下单与付款动作，并注入故障用于稳定性演练。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MockChannelGateway {

    public static final int CHANNEL_MOCK = 9;

    private final PaymentChaosState chaosState;
    private final ChannelBillMapper channelBillMapper;

    private void checkChaosFail(String biz) {
        int failRate = chaosState.getPaymentFailRate();
        if (failRate > 0 && ThreadLocalRandom.current().nextInt(100) < failRate) {
            log.warn("模拟渠道故障（混沌演练）：{} 失败, failRate={}%", biz, failRate);
            throw new RuntimeException("渠道系统繁忙（混沌演练注入故障）");
        }
    }

    /** 收银台下单：返回支付页面地址 */
    public String createPayment(String payNo, BigDecimal amount) {
        checkChaosFail("收银台下单");
        return "/pay/" + payNo;
    }

    /**
     * 执行支付：生成渠道交易号并落渠道账单（模拟渠道侧记账）。
     * 金额篡改注入：渠道账单金额写成 0.01，模拟"渠道少记/错记"场景。
     */
    @Transactional(rollbackFor = Exception.class)
    public String executePay(String payNo, String orderNo, BigDecimal amount) {
        checkChaosFail("支付");
        String channelTradeNo = "CH" + System.currentTimeMillis()
                + ThreadLocalRandom.current().nextInt(1000, 9999);
        BigDecimal billAmount = chaosState.isPaymentAmountTamper()
                ? new BigDecimal("0.01") : amount;
        ChannelBill bill = new ChannelBill();
        bill.setChannel(CHANNEL_MOCK);
        bill.setChannelTradeNo(channelTradeNo);
        bill.setOrderNo(orderNo);
        bill.setAmount(billAmount);
        bill.setBillDate(LocalDate.now());
        channelBillMapper.insert(bill);
        if (chaosState.isPaymentAmountTamper()) {
            log.warn("混沌演练：渠道账单金额被篡改为 0.01（原金额 {}）", amount);
        }
        return channelTradeNo;
    }
}
