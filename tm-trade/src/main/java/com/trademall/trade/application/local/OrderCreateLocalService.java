package com.trademall.trade.application.local;

import com.trademall.trade.application.tx.DuplicateOrderSignal;
import com.trademall.trade.application.tx.OrderCreateTxService.OrderCreateCmd;
import com.trademall.trade.application.tx.OrderCreateTxService.PurchaseLine;
import com.trademall.trade.domain.order.Order;
import com.trademall.trade.domain.order.OrderItem;
import com.trademall.trade.domain.order.OrderStateMachine;
import com.trademall.trade.domain.order.OrderStatus;
import com.trademall.trade.domain.shared.IdempotencyRecord;
import com.trademall.trade.infrastructure.persistence.mapper.IdempotencyMapper;
import com.trademall.trade.infrastructure.persistence.mapper.OrderItemMapper;
import com.trademall.trade.infrastructure.persistence.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 下单本地写（G1 内的 AT 分支）：幂等表 + 订单 + 明细 + 状态流水，同一本地事务。
 * 旧 doCreateInTx 迁移：券锁定移出到 TCC 分支，清购物车移出到事务外。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCreateLocalService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStateMachine stateMachine;
    private final IdempotencyMapper idempotencyMapper;

    @Transactional(rollbackFor = Exception.class)
    public void persistOrder(OrderCreateCmd cmd) {
        // 幂等表：唯一索引 (biz_type, biz_key) 兜底，冲突触发全局回滚并返回首次订单
        try {
            IdempotencyRecord rec = new IdempotencyRecord();
            rec.setBizType(cmd.idempotencyBizType());
            rec.setBizKey(cmd.idempotencyBizKey());
            rec.setOrderNo(cmd.orderNo());
            rec.setResult("");
            idempotencyMapper.insert(rec);
        } catch (DuplicateKeyException e) {
            throw new DuplicateOrderSignal();
        }
        // 订单落库
        Order order = new Order();
        order.setOrderNo(cmd.orderNo());
        order.setUserId(cmd.userId());
        order.setTotalAmount(cmd.totalAmount());
        order.setDiscountAmount(cmd.discountAmount() == null ? BigDecimal.ZERO : cmd.discountAmount());
        order.setPayAmount(cmd.payAmount());
        order.setStatus(OrderStatus.WAIT_PAY);
        order.setSource(cmd.source());
        order.setUserCouponId(cmd.userCouponId());
        order.setReceiverName(cmd.receiverName() == null ? "" : cmd.receiverName());
        order.setReceiverPhone(cmd.receiverPhone() == null ? "" : cmd.receiverPhone());
        order.setReceiverAddress(cmd.receiverAddress() == null ? "" : cmd.receiverAddress());
        order.setRemark(cmd.remark() == null ? "" : cmd.remark());
        order.setVersion(0);
        orderMapper.insert(order);
        // 订单明细（商品快照）
        for (PurchaseLine line : cmd.lines()) {
            OrderItem oi = new OrderItem();
            oi.setOrderNo(cmd.orderNo());
            oi.setProductId(line.productId());
            oi.setProductTitle(line.title());
            oi.setProductImage(line.image());
            oi.setPrice(line.price());
            oi.setQuantity(line.quantity());
            oi.setTotalAmount(line.price().multiply(BigDecimal.valueOf(line.quantity())));
            orderItemMapper.insert(oi);
        }
        // 状态流水（与业务同事务，修复旧 REQUIRES_NEW 隐患）
        stateMachine.recordEvent(cmd.orderNo(), 0, OrderStatus.WAIT_PAY,
                OrderStateMachine.EVENT_CREATE, cmd.source() == 2 ? "秒杀订单创建" : "订单创建");
        log.info("订单落库成功 orderNo={} userId={} payAmount={}", cmd.orderNo(), cmd.userId(), cmd.payAmount());
    }
}
