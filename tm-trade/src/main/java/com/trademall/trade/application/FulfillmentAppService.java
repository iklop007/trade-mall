package com.trademall.trade.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.trademall.trade.application.local.OrderStateLocalService;
import com.trademall.trade.domain.fulfillment.Fulfillment;
import com.trademall.trade.domain.order.Order;
import com.trademall.trade.domain.order.OrderStatus;
import com.trademall.trade.infrastructure.persistence.mapper.FulfillmentMapper;
import com.trademall.trade.infrastructure.persistence.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 履约应用服务：PAY_SUCCESS 消费 → 模拟发货；定时任务 → 模拟签收/完成。
 * 生产环境为履约中心对接 WMS 回传，此处演示最小闭环。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FulfillmentAppService {

    private static final List<String> LOGISTICS_COMPANIES = List.of("顺丰速运", "京东物流", "中通快递", "圆通速递");

    private final FulfillmentMapper fulfillmentMapper;
    private final OrderMapper orderMapper;
    private final OrderStateLocalService orderStateLocalService;

    /** PAY_SUCCESS 消费：订单 20→30 + 履约单（order_no 唯一键幂等） */
    @Transactional(rollbackFor = Exception.class)
    public void onPaySuccess(String orderNo) {
        Fulfillment existing = fulfillmentMapper.selectOne(
                new QueryWrapper<Fulfillment>().eq("order_no", orderNo));
        if (existing != null) {
            log.info("履约单已存在，跳过重复消息 orderNo={}", orderNo);
            return;
        }
        int rows = orderStateLocalService.markOrderShipped(orderNo);
        if (rows == 0) {
            log.warn("订单状态已变化，跳过发货 orderNo={}", orderNo);
            return;
        }
        Fulfillment fulfillment = new Fulfillment();
        fulfillment.setShipNo(IdWorker.getIdStr());
        fulfillment.setOrderNo(orderNo);
        fulfillment.setLogisticsCompany(LOGISTICS_COMPANIES.get(ThreadLocalRandom.current().nextInt(LOGISTICS_COMPANIES.size())));
        fulfillment.setLogisticsNo("SF" + System.currentTimeMillis() % 100000000L);
        fulfillment.setStatus(2);
        fulfillment.setShipTime(LocalDateTime.now());
        fulfillmentMapper.insert(fulfillment);
        log.info("履约发货完成 orderNo={} shipNo={}", orderNo, fulfillment.getShipNo());
    }

    /** 已发货超时自动签收（30→40 + 履约单 2→3） */
    @Transactional(rollbackFor = Exception.class)
    public int signExpiredOrders(long signSeconds) {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(signSeconds);
        List<Order> orders = orderMapper.selectList(new QueryWrapper<Order>()
                .eq("status", OrderStatus.SHIPPED)
                .le("ship_time", deadline)
                .orderByAsc("ship_time")
                .last("LIMIT 50"));
        int count = 0;
        for (Order order : orders) {
            if (orderStateLocalService.markOrderSigned(order.getOrderNo()) > 0) {
                fulfillmentMapper.markSigned(order.getOrderNo());
                count++;
            }
        }
        return count;
    }

    /** 已签收超时自动确认完成（40→50） */
    @Transactional(rollbackFor = Exception.class)
    public int completeExpiredOrders(long completeSeconds) {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(completeSeconds);
        List<Order> orders = orderMapper.selectList(new QueryWrapper<Order>()
                .eq("status", OrderStatus.SIGNED)
                .le("sign_time", deadline)
                .orderByAsc("sign_time")
                .last("LIMIT 50"));
        int count = 0;
        for (Order order : orders) {
            if (orderStateLocalService.markOrderCompleted(order.getOrderNo()) > 0) {
                count++;
            }
        }
        return count;
    }
}
