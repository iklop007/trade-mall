package com.trademall.trade.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.trade.application.tx.OrderCreateTxService.OrderCreateCmd;
import com.trademall.trade.application.tx.OrderCreateTxService.PurchaseLine;
import com.trademall.trade.application.tx.SeckillOrderCreateTxService;
import com.trademall.trade.domain.shared.IdempotencyRecord;
import com.trademall.trade.infrastructure.persistence.mapper.IdempotencyMapper;
import com.trademall.trade.infrastructure.rpc.CatalogFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 秒杀异步建单（SECKILL_ORDER_CREATE 消费入口）：
 * 幂等预检 → 商品校验 → G4 全局事务（库存 TCC + 营销 AT 绑单 + 本地 AT 落单）。
 *
 * 订单号确定性生成（activityId+userId 派生）：消息重试/G4 重试不会产生新订单号，
 * 与库存台账唯一键 (order_no, product_id) 共同保证重试安全。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderCreateAppService {

    private static final String IDEMPOTENCY_TYPE = Constants.IdempotencyBizType.SECKILL_ORDER_CREATE;

    private final IdempotencyMapper idempotencyMapper;
    private final CatalogFacade catalogFacade;
    private final SeckillOrderCreateTxService seckillOrderCreateTxService;

    public String handle(Long activityId, Long userId, Long productId, BigDecimal seckillPrice) {
        String bizKey = activityId + ":" + userId;
        // 幂等预检：已建过单直接跳过（重复消息）
        IdempotencyRecord existing = idempotencyMapper.selectOne(new QueryWrapper<IdempotencyRecord>()
                .eq("biz_type", IDEMPOTENCY_TYPE).eq("biz_key", bizKey));
        if (existing != null) {
            log.info("秒杀订单已创建，幂等跳过 activityId={} userId={}", activityId, userId);
            return existing.getOrderNo();
        }
        // 商品校验（BizException 由监听器 ack 丢弃）
        var sku = catalogFacade.getOnSaleSku(productId);
        // 确定性订单号：同一用户同一活动全局唯一
        String orderNo = String.format("S%010d%010d", activityId, userId);
        OrderCreateCmd cmd = new OrderCreateCmd(orderNo, userId, 2, null,
                seckillPrice, BigDecimal.ZERO, seckillPrice,
                List.of(new PurchaseLine(productId, 1, seckillPrice, sku.getTitle(), sku.getMainImage())),
                "演示用户", "13800138000", "北京市朝阳区演示地址", "秒杀订单",
                IDEMPOTENCY_TYPE, bizKey);
        seckillOrderCreateTxService.createGlobal(cmd, activityId);
        log.info("秒杀订单创建成功 activityId={} userId={} orderNo={}", activityId, userId, orderNo);
        return orderNo;
    }

    public boolean isCreated(Long activityId, Long userId) {
        return idempotencyMapper.selectOne(new QueryWrapper<IdempotencyRecord>()
                .eq("biz_type", IDEMPOTENCY_TYPE)
                .eq("biz_key", activityId + ":" + userId)) != null;
    }
}
