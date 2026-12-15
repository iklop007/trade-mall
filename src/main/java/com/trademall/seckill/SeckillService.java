package com.trademall.seckill;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.common.BizException;
import com.trademall.common.Constants;
import com.trademall.common.ResultCode;
import com.trademall.outbox.OutboxPublisher;
import com.trademall.product.entity.Product;
import com.trademall.product.mapper.ProductMapper;
import com.trademall.seckill.entity.SeckillActivity;
import com.trademall.seckill.entity.SeckillOrder;
import com.trademall.seckill.mapper.SeckillActivityMapper;
import com.trademall.seckill.mapper.SeckillOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 秒杀域 —— 大促高并发场景核心。
 *
 * 三级防护：
 *   1. 接口限流（Redis 滑动窗口，见 RateLimitAspect）：挡住无效洪峰
 *   2. Redis Lua 原子扣减活动库存：秒级响应，绝大流量到此为止
 *   3. DB 条件更新兜底（stock_sold < stock_total）：超卖的最后一道防线
 *
 * 防重：唯一索引 (activity_id, user_id)，一人一单。
 * 异步：抢购成功写本地消息表，由消费者异步创建订单（削峰 + 解耦）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillService {

    private static final String SECKILL_STOCK_KEY = "seckill:stock:";

    private final SeckillActivityMapper activityMapper;
    private final SeckillOrderMapper seckillOrderMapper;
    private final ProductMapper productMapper;
    private final OutboxPublisher outboxPublisher;
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> seckillDeductScript;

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
        for (SeckillActivity a : activities) {
            warmActivity(a);
        }
        log.info("秒杀库存预热完成，共 {} 个活动", activities.size());
    }

    public void warmActivity(SeckillActivity activity) {
        int remaining = activity.getStockTotal() - activity.getStockSold();
        redisTemplate.opsForValue().set(SECKILL_STOCK_KEY + activity.getId(), String.valueOf(remaining));
    }

    /** 活动列表（含商品信息与剩余库存） */
    public List<ActivityVO> listActivities() {
        QueryWrapper<SeckillActivity> qw = new QueryWrapper<>();
        qw.in("status", 0, 1).orderByAsc("status").orderByAsc("end_time");
        return activityMapper.selectList(qw).stream().map(this::toVO).toList();
    }

    public ActivityVO getActivity(Long activityId) {
        SeckillActivity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "活动不存在");
        }
        return toVO(activity);
    }

    private ActivityVO toVO(SeckillActivity a) {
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
        Product p = productMapper.selectById(a.getProductId());
        if (p != null) {
            vo.productTitle = p.getTitle();
            vo.productImage = p.getMainImage();
            vo.productPrice = p.getPrice();
        }
        vo.remaining = getRemaining(a.getId());
        return vo;
    }

    /** Redis 剩余库存（DB 兜底） */
    public Integer getRemaining(Long activityId) {
        try {
            String v = redisTemplate.opsForValue().get(SECKILL_STOCK_KEY + activityId);
            if (v != null) {
                return Math.max(0, Integer.parseInt(v));
            }
        } catch (Exception ignored) {
        }
        SeckillActivity a = activityMapper.selectById(activityId);
        return a == null ? 0 : Math.max(0, a.getStockTotal() - a.getStockSold());
    }

    /**
     * 抢购
     */
    @Transactional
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
        // Redis Lua 原子扣减（快路径）
        Long result;
        try {
            result = redisTemplate.execute(seckillDeductScript,
                    List.of(SECKILL_STOCK_KEY + activityId));
            if (result == null || result == -1L) {
                warmActivity(activity);
                result = redisTemplate.execute(seckillDeductScript,
                        List.of(SECKILL_STOCK_KEY + activityId));
            }
        } catch (Exception e) {
            log.error("秒杀库存缓存异常", e);
            result = null;
        }
        if (result != null && result == 0L) {
            throw new BizException(ResultCode.SECKILL_SOLD_OUT);
        }
        // 本地消息表：异步创建订单（与防重记录同事务提交）
        Map<String, Object> payload = new HashMap<>();
        payload.put("activityId", activityId);
        payload.put("userId", userId);
        payload.put("productId", activity.getProductId());
        payload.put("seckillPrice", activity.getSeckillPrice());
        outboxPublisher.publish(Constants.OutboxTopic.SECKILL_ORDER_CREATE,
                activityId + ":" + userId, payload);
        log.info("秒杀抢购成功 activityId={} userId={}", activityId, userId);
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("message", "抢购成功，订单生成中，请稍后在订单列表查看");
        return resultMap;
    }

    /** 管理端创建活动 */
    @Transactional
    public SeckillActivity createActivity(String name, Long productId, BigDecimal seckillPrice,
                                          Integer stockTotal, Integer limitPerUser,
                                          LocalDateTime startTime, LocalDateTime endTime) {
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
        }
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
        warmActivity(activity);
        log.info("秒杀活动创建成功 id={} name={}", activity.getId(), name);
        return activity;
    }
}
