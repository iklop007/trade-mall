package com.trademall.fulfillment;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trademall.common.Constants;
import com.trademall.fulfillment.entity.Fulfillment;
import com.trademall.fulfillment.mapper.FulfillmentMapper;
import com.trademall.order.OrderService;
import com.trademall.order.OrderStateMachine;
import com.trademall.order.OrderStatus;
import com.trademall.order.entity.Order;
import com.trademall.outbox.OutboxConsumer;
import com.trademall.outbox.entity.OutboxMessage;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * PAY_SUCCESS 消费者（履约域）：
 * 支付成功 -> 创建履约单 -> 订单"已发货"。
 * 消费幂等：履约单唯一索引 (order_no) 兜底，重复消费直接跳过。
 * 生产环境此处为履约中心消费 MQ，对接 WMS 仓库系统回传发货状态。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaySuccessConsumer implements OutboxConsumer {

    private static final List<String> LOGISTICS_COMPANIES = List.of("顺丰速运", "京东物流", "中通快递", "圆通速递");

    private final FulfillmentMapper fulfillmentMapper;
    private final OrderService orderService;
    private final OrderStateMachine stateMachine;
    private final ObjectMapper objectMapper;

    @Override
    public String topic() {
        return Constants.OutboxTopic.PAY_SUCCESS;
    }

    @Override
    @SneakyThrows
    @Transactional
    public void consume(OutboxMessage message) {
        JsonNode payload = objectMapper.readTree(message.getPayload());
        String orderNo = payload.get("orderNo").asText();
        // 幂等：履约单已存在则跳过（消息重复投递）
        Fulfillment existing = fulfillmentMapper.selectOne(
                new QueryWrapper<Fulfillment>().eq("order_no", orderNo));
        if (existing != null) {
            log.info("履约单已存在，跳过重复消息 orderNo={}", orderNo);
            return;
        }
        Order order = orderService.getByOrderNo(orderNo);
        if (order == null) {
            log.warn("订单不存在，跳过履约 orderNo={}", orderNo);
            return;
        }
        // 订单 20 -> 30 条件更新（若订单已退款/关闭则跳过）
        int rows = orderService.markOrderShipped(order);
        if (rows == 0) {
            log.warn("订单状态已变化，跳过发货 orderNo={} status={}", orderNo, order.getStatus());
            return;
        }
        stateMachine.recordEvent(orderNo, OrderStatus.PAID, OrderStatus.SHIPPED,
                OrderStateMachine.EVENT_SHIP, "仓库发货");
        // 创建履约单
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
}
