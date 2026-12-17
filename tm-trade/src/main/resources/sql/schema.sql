-- tm_trade 交易库（幂等，可重复执行）
CREATE TABLE IF NOT EXISTS t_order (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '订单ID',
    order_no         VARCHAR(32)   NOT NULL COMMENT '订单号（雪花ID）',
    user_id          BIGINT        NOT NULL COMMENT '用户ID',
    total_amount     DECIMAL(10,2) NOT NULL COMMENT '商品总额',
    discount_amount  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '优惠金额',
    pay_amount       DECIMAL(10,2) NOT NULL COMMENT '应付金额',
    status           TINYINT       NOT NULL DEFAULT 10 COMMENT '状态 10待支付 20已支付 30已发货 40已签收 50已完成 60已关闭 70退款中 80已退款',
    source           TINYINT       NOT NULL DEFAULT 1 COMMENT '来源 1普通 2秒杀',
    user_coupon_id   BIGINT        NULL COMMENT '使用的用户券ID',
    receiver_name    VARCHAR(32)   NOT NULL DEFAULT '' COMMENT '收货人',
    receiver_phone   VARCHAR(20)   NOT NULL DEFAULT '' COMMENT '收货电话',
    receiver_address VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '收货地址',
    remark           VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '订单备注',
    pay_time         DATETIME      NULL COMMENT '支付时间',
    ship_time        DATETIME      NULL COMMENT '发货时间',
    sign_time        DATETIME      NULL COMMENT '签收时间',
    complete_time    DATETIME      NULL COMMENT '完成时间',
    close_time       DATETIME      NULL COMMENT '关闭时间',
    close_reason     VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '关闭原因',
    version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user_status (user_id, status),
    KEY idx_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

CREATE TABLE IF NOT EXISTS t_order_item (
    id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '明细ID',
    order_no       VARCHAR(32)   NOT NULL COMMENT '订单号',
    product_id     BIGINT        NOT NULL COMMENT '商品ID',
    product_title  VARCHAR(128)  NOT NULL COMMENT '商品标题快照',
    product_image  VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '商品主图快照',
    price          DECIMAL(10,2) NOT NULL COMMENT '成交单价快照',
    quantity       INT           NOT NULL COMMENT '数量',
    total_amount   DECIMAL(10,2) NOT NULL COMMENT '小计',
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细表';

CREATE TABLE IF NOT EXISTS t_order_event (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '事件ID',
    order_no    VARCHAR(32) NOT NULL COMMENT '订单号',
    from_status TINYINT     NOT NULL COMMENT '变更前状态',
    to_status   TINYINT     NOT NULL COMMENT '变更后状态',
    event_type  VARCHAR(32) NOT NULL COMMENT '事件类型',
    remark      VARCHAR(255) NOT NULL DEFAULT '' COMMENT '备注',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单状态流水表';

-- 通用幂等表：biz_type + biz_key 唯一索引是幂等的最后一道防线
CREATE TABLE IF NOT EXISTS t_idempotency (
    id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
    biz_type   VARCHAR(32)   NOT NULL COMMENT '业务类型',
    biz_key    VARCHAR(64)   NOT NULL COMMENT '业务唯一键',
    order_no   VARCHAR(32)   NOT NULL DEFAULT '' COMMENT '关联订单号',
    result     VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '幂等返回结果',
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_biz (biz_type, biz_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='幂等记录表';

CREATE TABLE IF NOT EXISTS t_fulfillment (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '履约单ID',
    ship_no           VARCHAR(32) NOT NULL COMMENT '发货单号',
    order_no          VARCHAR(32) NOT NULL COMMENT '订单号',
    logistics_company VARCHAR(32) NOT NULL DEFAULT '' COMMENT '物流公司',
    logistics_no      VARCHAR(64) NOT NULL DEFAULT '' COMMENT '物流单号',
    status            TINYINT     NOT NULL DEFAULT 2 COMMENT '状态 2已发货 3已签收',
    ship_time         DATETIME    NOT NULL COMMENT '发货时间',
    sign_time         DATETIME    NULL COMMENT '签收时间',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ship_no (ship_no),
    UNIQUE KEY uk_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='履约发货表';

CREATE TABLE IF NOT EXISTS t_refund (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '售后单ID',
    refund_no     VARCHAR(32)   NOT NULL COMMENT '售后单号',
    order_no      VARCHAR(32)   NOT NULL COMMENT '订单号',
    user_id       BIGINT        NOT NULL COMMENT '用户ID',
    refund_amount DECIMAL(10,2) NOT NULL COMMENT '退款金额',
    reason        VARCHAR(255)  NOT NULL COMMENT '退款原因',
    status        TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1申请中 2已同意 3已拒绝 4退款成功 5退款失败',
    audit_remark  VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '审核备注',
    refund_time   DATETIME      NULL COMMENT '退款完成时间',
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    KEY idx_order (order_no),
    KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='售后退款表';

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

-- Seata AT undo_log（本地写均为 AT 分支，G1/G2/G3/G4 回滚依赖）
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
