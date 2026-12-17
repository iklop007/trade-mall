package com.trademall.trade.infrastructure.rpc;

import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.marketing.MarketingOpsRpcService;
import com.trademall.api.payment.PaymentOpsRpcService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * 管理端 Ops 聚合防腐层：任一依赖失败单项降级（0/空），总览不因单服务故障不可用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpsFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private PaymentOpsRpcService paymentOpsRpcService;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private MarketingOpsRpcService marketingOpsRpcService;

    public BigDecimal todayPayAmount() {
        try {
            return paymentOpsRpcService.todayPayAmount();
        } catch (Exception e) {
            log.warn("支付指标聚合降级", e);
            return BigDecimal.ZERO;
        }
    }

    public long countOpenDiffs() {
        try {
            return paymentOpsRpcService.countOpenDiffs();
        } catch (Exception e) {
            log.warn("对账指标聚合降级", e);
            return 0;
        }
    }

    public long countCouponPending() {
        try {
            return marketingOpsRpcService.countCouponPending();
        } catch (Exception e) {
            log.warn("营销指标聚合降级", e);
            return 0;
        }
    }

    public List<DeadMessageDTO> listPaymentDeadOutbox() {
        try {
            return paymentOpsRpcService.listDeadOutbox();
        } catch (Exception e) {
            log.warn("支付死信聚合降级", e);
            return List.of();
        }
    }

    public List<DeadMessageDTO> listMarketingDeadOutbox() {
        try {
            return marketingOpsRpcService.listDeadOutbox();
        } catch (Exception e) {
            log.warn("营销死信聚合降级", e);
            return List.of();
        }
    }

    public int requeuePaymentOutbox(Long id) {
        try {
            return paymentOpsRpcService.requeueOutbox(id);
        } catch (Exception e) {
            log.warn("支付死信重投调用失败 id={}", id, e);
            return 0;
        }
    }

    public int requeueMarketingOutbox(Long id) {
        try {
            return marketingOpsRpcService.requeueOutbox(id);
        } catch (Exception e) {
            log.warn("营销死信重投调用失败 id={}", id, e);
            return 0;
        }
    }

    public ChaosStatusDTO aggregateChaos(ChaosStatusDTO base) {
        try {
            ChaosStatusDTO payment = paymentOpsRpcService.getChaos();
            base.setPaymentFailRate(payment.getPaymentFailRate());
            base.setPaymentAmountTamper(payment.getPaymentAmountTamper());
        } catch (Exception e) {
            log.warn("支付混沌状态聚合降级", e);
        }
        try {
            ChaosStatusDTO marketing = marketingOpsRpcService.getChaos();
            base.setCouponFail(marketing.getCouponFail());
        } catch (Exception e) {
            log.warn("营销混沌状态聚合降级", e);
        }
        return base;
    }

    public void resetRemoteChaos() {
        try {
            paymentOpsRpcService.resetChaos();
        } catch (Exception e) {
            log.warn("支付混沌重置降级", e);
        }
        try {
            marketingOpsRpcService.resetChaos();
        } catch (Exception e) {
            log.warn("营销混沌重置降级", e);
        }
    }
}
