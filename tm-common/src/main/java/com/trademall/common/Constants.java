package com.trademall.common;

/**
 * 全局业务常量
 */
public final class Constants {

    private Constants() {
    }

    /** 库存变更类型 */
    public static final class StockChange {
        /** 预扣（下单） */
        public static final int PRE_DEDUCT = 1;
        /** 确认扣减（支付成功） */
        public static final int CONFIRM = 2;
        /** 回补（关单/下单回滚释放） */
        public static final int RELEASE = 3;
        /** 确认扣减回退（G2 stockConfirm.cancel：2→1 逆迁移） */
        public static final int CONFIRM_CANCEL = 4;
        /** 退款回补回退（G3 stockRestock.cancel：5→2 逆迁移） */
        public static final int RESTOCK_CANCEL = 5;
    }

    /** 用户券状态 */
    public static final class UserCouponStatus {
        /** 未使用 */
        public static final int UNUSED = 1;
        /** 已锁定（下单） */
        public static final int LOCKED = 2;
        /** 已使用（支付成功） */
        public static final int USED = 3;
        /** 已过期 */
        public static final int EXPIRED = 4;
    }

    /** 支付流水状态 */
    public static final class PaymentStatus {
        /** 待支付 */
        public static final int WAIT_PAY = 1;
        /** 支付成功 */
        public static final int SUCCESS = 2;
        /** 支付失败 */
        public static final int FAIL = 3;
        /** 已退款 */
        public static final int REFUNDED = 4;
    }

    /** 售后单状态 */
    public static final class RefundStatus {
        /** 申请中 */
        public static final int APPLYING = 1;
        /** 已同意 */
        public static final int APPROVED = 2;
        /** 已拒绝 */
        public static final int REJECTED = 3;
        /** 退款成功 */
        public static final int SUCCESS = 4;
        /** 退款失败 */
        public static final int FAIL = 5;
    }

    /** 本地消息表状态（投递语义） */
    public static final class OutboxStatus {
        /** 待投递 */
        public static final int PENDING = 0;
        /** 投递中 */
        public static final int SENDING = 1;
        /** 已投递（发送到 RocketMQ 成功） */
        public static final int SENT = 2;
        /** 死信（超过最大重试，需人工介入） */
        public static final int DEAD = 3;
    }

    /**
     * 库存预占台账状态（TCC 业务资源句柄，跨全局事务衔接的唯一事实）：
     * 1=RESERVED（G1 预扣）2=CONFIRMED（G2 确认扣减）3=RELEASED（关单释放）
     * 4=CANCELLED（G1 回滚释放）5=RESTOCKED（G3 退款回补）
     */
    public static final class StockReservationStatus {
        public static final int RESERVED = 1;
        public static final int CONFIRMED = 2;
        public static final int RELEASED = 3;
        public static final int CANCELLED = 4;
        public static final int RESTOCKED = 5;
    }

    /** 消息主题（outbox topic == RocketMQ topic） */
    public static final class MqTopics {
        /** 支付成功 → 履约发货 */
        public static final String PAY_SUCCESS = "PAY_SUCCESS";
        /** 订单关闭 → 库存回补/优惠券释放 */
        public static final String ORDER_CLOSED = "ORDER_CLOSED";
        /** 秒杀成功 → 异步创建订单 */
        public static final String SECKILL_ORDER_CREATE = "SECKILL_ORDER_CREATE";
    }

    /** 幂等业务类型（tm_trade.t_idempotency） */
    public static final class IdempotencyBizType {
        /** 普通下单 */
        public static final String CREATE_ORDER = "CREATE_ORDER";
        /** 秒杀异步建单 */
        public static final String SECKILL_ORDER_CREATE = "SECKILL_ORDER_CREATE";
    }

    /** 对账差异类型 */
    public static final class ReconDiff {
        /** 平台有、渠道无（单边账） */
        public static final int PLATFORM_ONLY = 1;
        /** 渠道有、平台无（单边账） */
        public static final int CHANNEL_ONLY = 2;
        /** 金额不一致 */
        public static final int AMOUNT_MISMATCH = 3;
    }
}
