package com.trademall.marketing.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.product.ProductRpcService;
import com.trademall.api.product.dto.SkuDTO;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.common.mq.outbox.OutboxPublisher;
import com.trademall.marketing.domain.seckill.SeckillActivity;
import com.trademall.marketing.domain.seckill.SeckillOrder;
import com.trademall.marketing.infrastructure.cache.RedisSeckillCache;
import com.trademall.marketing.infrastructure.persistence.mapper.SeckillActivityMapper;
import com.trademall.marketing.infrastructure.persistence.mapper.SeckillOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 秒杀应用服务 —— 大促高并发场景核心（营销域内）。
 *
 * 三级防护：
 *   1. 接口限流（Redis 滑动窗口 RateLimitAspect）：挡住无效洪峰
 *   2. Redis Lua 原子扣减活动库存：秒级响应
 *   3. DB 条件更新兜底（stock_sold < stock_total，交易域 bindOrder 内执行）
 *
 * 防重：唯一索引 (activity_id, user_id) 一人一单。
 * 异步：抢购成功写本地消息表，交易域消费者异步建单（削峰 + 解耦）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillAppService {

    private final SeckillActivityMapper activityMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final RedisSeckillCache seckillCache;
    private final OutboxPublisher outboxPublisher;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private ProductRpcService productRpcService;

    public static class ActivityVO {
        public Long id;
        public String name;
        public Long productId;
        public String productTitle;
        public String productImage;
        public BigDecimal productPrice;
        public BigDecimal seckillPrice;
        public Integer stockTotal;
        public Integer stockSold;
        public Integer remaining;
        public LocalDateTime startTime;
        public LocalDateTime endTime;
        public Integer status;
    }

    /** 预热活动库存到 Redis（启动 + 活动创建时调用） */
    public void warmActivities() {
        List<SeckillActivity> activities = activityMapper.selectList(
                new QueryWrapper<SeckillActivity>().in("status", 0, 1));
        activities.forEach(seckillCache::warmActivity);
        log.info("秒杀库存预热完成，共 {} 个活动", activities.size());
    }

    /** 活动列表（含商品信息与剩余库存，商品信息经 RPC 批量获取） */
    public List<ActivityVO> listActivities() {
        QueryWrapper<SeckillActivity> qw = new QueryWrapper<>();
        qw.in("status", 0, 1).orderByAsc("status").orderByAsc("end_time");
        List<SeckillActivity> activities = activityMapper.selectList(qw);
        Map<Long, SkuDTO> skuMap = loadSkus(activities);
        return activities.stream().map(a -> toVO(a, skuMap.get(a.getProductId()))).toList();
    }

    public ActivityVO getActivity(Long activityId) {
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "活动不存在");
        }
        SkuDTO sku = null;
        try {
            sku = productRpcService.listSkus(List.of(activity.getProductId()))
                    .stream().findFirst().orElse(null);
        } catch (Exception e) {
            log.warn("商品信息查询降级 activityId={}", activityId, e);
        }
        return toVO(activity, sku);
    }

    private Map<Long, SkuDTO> loadSkus(List<SeckillActivity> activities) {
        try {
            return productRpcService.listSkus(activities.stream().map(SeckillActivity::getProductId).distinct().toList())
                    .stream().collect(java.util.stream.Collectors.toMap(SkuDTO::getId, s -> s));
        } catch (Exception e) {
            log.warn("商品信息批量查询降级", e);
            return Map.of();
        }
    }

    private ActivityVO toVO(SeckillActivity a, SkuDTO sku) {
        ActivityVO vo = new ActivityVO();
        vo.id = a.getId();
        vo.name = a.getName();
        vo.productId = a.getProductId();
        vo.seckillPrice = a.getSeckillPrice();
        vo.stockTotal = a.getStockTotal();
        vo.stockSold = a.getStockSold();
        vo.startTime = a.getStartTime();
        vo.endTime = a.getEndTime();
        vo.status = a.getStatus();
        if (sku != null) {
            vo.productTitle = sku.getTitle();
            vo.productImage = sku.getMainImage();
            vo.productPrice = sku.getPrice();
        }
        vo.remaining = seckillCache.getRemaining(a);
        return vo;
    }

    /**
     * 抢购：防重 + Redis 扣减 + 本地消息表（与防重记录同事务）
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> buy(Long userId, Long activityId) {
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null || activity.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "活动未开始或已结束");
        }
        // 防重：唯一索引 (activity_id, user_id)，一人一单
        try {
            SeckillOrder so = new SeckillOrder();
            so.setActivityId(activityId);
            so.setUserId(userId);
            so.setOrderNo("");
            seckillOrderMapper.insert(so);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.SECKILL_DUPLICATE, "您已抢购过该商品，请勿重复购买");
        }
        // Redis Lua 原子扣减（快路径）；key 未预热 -1 → 预热后重试；异常 → 跳过（DB 兜底）
        int deducted = seckillCache.deductWithWarmup(activity);
        if (deducted == 0) {
            throw new BizException(ResultCode.SECKILL_SOLD_OUT);
        }
        if (deducted == 1) {
            // 事务未提交时补偿 Redis（本地事务回滚 → 活动库存不能被多扣）
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        seckillCache.increment(activityId);
                    }
                }
            });
        }
        // 本地消息表：异步创建订单（与防重记录同事务提交）
        Map<String, Object> payload = new HashMap<>();
        payload.put("activityId", activityId);
        payload.put("userId", userId);
        payload.put("productId", activity.getProductId());
        payload.put("seckillPrice", activity.getSeckillPrice());
        outboxPublisher.publish(Constants.MqTopics.SECKILL_ORDER_CREATE,
                activityId + ":" + userId, payload);
        log.info("秒杀抢购成功 activityId={} userId={}", activityId, userId);
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("message", "抢购成功，订单生成中，请稍后在订单列表查看");
        return resultMap;
    }

    /** 管理端创建活动 */
    @Transactional(rollbackFor = Exception.class)
    public SeckillActivity createActivity(String name, Long productId, BigDecimal seckillPrice,
                                          Integer stockTotal, Integer limitPerUser,
                                          LocalDateTime startTime, LocalDateTime endTime) {
        SkuDTO product = productRpcService.getOnSaleSku(productId);
        if (seckillPrice.compareTo(product.getPrice()) >= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "秒杀价必须低于商品原价");
        }
        SeckillActivity activity = new SeckillActivity();
        activity.setName(name);
        activity.setProductId(productId);
        activity.setSeckillPrice(seckillPrice);
        activity.setStockTotal(stockTotal);
        activity.setStockSold(0);
        activity.setLimitPerUser(limitPerUser == null ? 1 : limitPerUser);
        activity.setStartTime(startTime);
        activity.setEndTime(endTime);
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(startTime)) {
            activity.setStatus(0);
        } else if (now.isBefore(endTime)) {
            activity.setStatus(1);
        } else {
            activity.setStatus(2);
        }
        activityMapper.insert(activity);
        seckillCache.warmActivity(activity);
        log.info("秒杀活动创建成功 id={} name={}", activity.getId(), name);
        return activity;
    }

    /** 活动实体查询（RPC 用，无 VO 组装） */
    public SeckillActivity getActivityRaw(Long activityId) {
        return activityMapper.selectById(activityId);
    }

    /** bindOrder（G4 内 AT 分支）：绑订单号 + DB 兜底销量，全局回滚自动 undo */
    @Transactional(rollbackFor = Exception.class)
    public void bindOrder(Long activityId, Long userId, String orderNo) {
        int rows = seckillOrderMapper.bindOrder(activityId, userId, orderNo);
        if (rows == 0) {
            SeckillOrder existing = seckillOrderMapper.selectOne(new QueryWrapper<SeckillOrder>()
                    .eq("activity_id", activityId).eq("user_id", userId));
            if (existing != null && orderNo.equals(existing.getOrderNo())) {
                log.info("秒杀订单已绑定，幂等跳过 activityId={} userId={} orderNo={}", activityId, userId, orderNo);
                return;
            }
            throw new BizException(ResultCode.BIZ_ERROR, "秒杀记录不存在或已绑定");
        }
        int sold = activityMapper.incrSold(activityId);
        if (sold == 0) {
            throw new BizException(ResultCode.SECKILL_SOLD_OUT);
        }
        // 同步 Redis 剩余（DB 兜底拦截时 Redis 可能虚高，由 SeckillStockSyncJob 自愈）
        seckillCache.sync(activityId);
    }
}
