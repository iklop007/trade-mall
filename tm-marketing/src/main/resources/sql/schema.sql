-- tm_marketing 营销库（幂等，可重复执行）
CREATE TABLE IF NOT EXISTS t_coupon (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '优惠券ID',
    name             VARCHAR(64)   NOT NULL COMMENT '券名称',
    type             TINYINT       NOT NULL DEFAULT 1 COMMENT '类型 1满减',
    threshold_amount DECIMAL(10,2) NOT NULL COMMENT '使用门槛金额',
    discount_amount  DECIMAL(10,2) NOT NULL COMMENT '优惠金额',
    total_qty        INT           NOT NULL COMMENT '发放总量',
    issued_qty       INT           NOT NULL DEFAULT 0 COMMENT '已发放数量',
    per_user_limit   INT           NOT NULL DEFAULT 1 COMMENT '每人限领',
    start_time       DATETIME      NOT NULL COMMENT '生效时间',
    end_time         DATETIME      NOT NULL COMMENT '失效时间',
    status           TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券表';

-- 用户券状态：1未使用 2已锁定(下单) 3已使用(支付成功) 4已过期
CREATE TABLE IF NOT EXISTS t_user_coupon (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '用户券ID',
    user_id     BIGINT      NOT NULL COMMENT '用户ID',
    coupon_id   BIGINT      NOT NULL COMMENT '优惠券ID',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态 1未使用 2已锁定 3已使用 4已过期',
    order_no    VARCHAR(32) NOT NULL DEFAULT '' COMMENT '锁定/使用的订单号',
    lock_time   DATETIME    NULL COMMENT '锁定时间',
    used_time   DATETIME    NULL COMMENT '使用时间',
    expire_time DATETIME    NOT NULL COMMENT '过期时间',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '领取时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_coupon (user_id, coupon_id),
    KEY idx_user_status (user_id, status),
    KEY idx_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券表';

CREATE TABLE IF NOT EXISTS t_seckill_activity (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '活动ID',
    name            VARCHAR(64)   NOT NULL COMMENT '活动名称',
    product_id      BIGINT        NOT NULL COMMENT '商品ID',
    seckill_price   DECIMAL(10,2) NOT NULL COMMENT '秒杀价',
    stock_total     INT           NOT NULL COMMENT '活动总库存',
    stock_sold      INT           NOT NULL DEFAULT 0 COMMENT '已售数量',
    limit_per_user  INT           NOT NULL DEFAULT 1 COMMENT '每人限购',
    start_time      DATETIME      NOT NULL COMMENT '开始时间',
    end_time        DATETIME      NOT NULL COMMENT '结束时间',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0未开始 1进行中 2已结束',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动表';

-- 秒杀防重：唯一索引 (activity_id, user_id) 保证一人一单
CREATE TABLE IF NOT EXISTS t_seckill_order (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
    activity_id BIGINT      NOT NULL COMMENT '活动ID',
    user_id     BIGINT      NOT NULL COMMENT '用户ID',
    order_no    VARCHAR(32) NOT NULL DEFAULT '' COMMENT '订单号',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_user (activity_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀下单记录表';

-- 本地消息表（id 雪花，投递语义：0待投递 1投递中 2已投递 3死信）
CREATE TABLE IF NOT EXISTS t_outbox (
    id              BIGINT        NOT NULL COMMENT 'ID（雪花，跨服务唯一）',
    topic           VARCHAR(32)   NOT NULL COMMENT '消息主题',
    biz_key         VARCHAR(64)   NOT NULL COMMENT '业务唯一键（消息去重）',
    payload         VARCHAR(2000) NOT NULL DEFAULT '' COMMENT '消息体 JSON',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0待投递 1投递中 2已投递 3死信',
    retry_count     INT           NOT NULL DEFAULT 0 COMMENT '已重试次数',
    max_retry       INT           NOT NULL DEFAULT 5 COMMENT '最大重试次数',
    next_retry_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下次重试时间',
    last_error      VARCHAR(500)  NOT NULL DEFAULT '' COMMENT '最近一次失败原因',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_topic_biz (topic, biz_key),
    KEY idx_status (status, next_retry_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本地消息表';

-- Seata TCC 防悬挂/幂等 fence 表（useTCCFence=true 必建）
CREATE TABLE IF NOT EXISTS tcc_fence_log (
    xid          VARCHAR(128) NOT NULL COMMENT '全局事务id',
    branch_id    BIGINT       NOT NULL COMMENT '分支事务id',
    action_name  VARCHAR(64)  NOT NULL COMMENT 'action名称',
    status       TINYINT      NOT NULL COMMENT '状态 1=TRIED 2=COMMITTED 3=ROLLBACKED 4=SUSPENDED',
    gmt_create   DATETIME(3)  NOT NULL COMMENT '创建时间',
    gmt_modified DATETIME(3)  NOT NULL COMMENT '修改时间',
    PRIMARY KEY (xid, branch_id),
    KEY idx_gmt_modified (gmt_modified),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='TCC防悬挂日志表';

-- Seata AT undo_log（G4 bindOrder 为 AT 分支，需要）
CREATE TABLE IF NOT EXISTS undo_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    branch_id     BIGINT       NOT NULL,
    xid           VARCHAR(128) NOT NULL,
    context       VARCHAR(128) NOT NULL,
    rollback_info LONGBLOB     NOT NULL,
    log_status    INT          NOT NULL,
    log_created   DATETIME(6)  NOT NULL,
    log_modified  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY ux_undo_log (xid, branch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Seata AT undo_log';

-- ShedLock 分布式锁表
CREATE TABLE IF NOT EXISTS shedlock (
    name       VARCHAR(64)  NOT NULL,
    lock_until TIMESTAMP(3) NOT NULL,
    locked_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    locked_by  VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ShedLock 分布式锁表';
