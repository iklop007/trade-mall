-- =====================================================================
-- trade_mall 电商交易系统建表脚本（幂等，可重复执行）
-- 设计原则：
--   1. 金额一律 DECIMAL(10,2)，禁止浮点，防止精度资损
--   2. 幂等/防重依赖唯一索引兜底（t_idempotency、t_payment_callback_log、
--      t_user_coupon、t_seckill_order、t_outbox）
--   3. 关键状态流转一律"条件更新"（UPDATE ... WHERE status = 旧状态），
--      以行锁/影响行数保证并发下的状态机正确性
--   4. 订单状态机码值：10待支付 20已支付 30已发货 40已签收
--      50已完成 60已关闭 70退款中 80已退款
-- =====================================================================

CREATE TABLE IF NOT EXISTS t_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    nickname    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '昵称',
    phone       VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '手机号',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS t_category (
    id      BIGINT      NOT NULL AUTO_INCREMENT COMMENT '分类ID',
    name    VARCHAR(32) NOT NULL COMMENT '分类名称',
    sort    INT         NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

CREATE TABLE IF NOT EXISTS t_product (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '商品ID',
    title           VARCHAR(128)  NOT NULL COMMENT '商品标题',
    subtitle        VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '副标题/卖点',
    category_id     BIGINT        NOT NULL COMMENT '分类ID',
    price           DECIMAL(10,2) NOT NULL COMMENT '售价',
    original_price  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '划线价',
    main_image      VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '主图',
    detail          VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '商品详情',
    sales           INT           NOT NULL DEFAULT 0 COMMENT '累计销量',
    status          TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1上架 0下架',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_category (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- 库存表：available=可售，locked=预扣（待支付），total=available+locked
-- 防超卖核心：扣减一律走条件更新 UPDATE ... WHERE available_stock >= ?
CREATE TABLE IF NOT EXISTS t_stock (
    product_id      BIGINT   NOT NULL COMMENT '商品ID',
    total_stock     INT      NOT NULL DEFAULT 0 COMMENT '总库存',
    available_stock INT      NOT NULL DEFAULT 0 COMMENT '可售库存',
    locked_stock    INT      NOT NULL DEFAULT 0 COMMENT '预扣锁定库存',
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存表';

-- 库存流水：每一次库存变更都有账可查，用于对账与审计
CREATE TABLE IF NOT EXISTS t_stock_log (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '流水ID',
    product_id      BIGINT      NOT NULL COMMENT '商品ID',
    order_no        VARCHAR(32) NOT NULL DEFAULT '' COMMENT '关联订单号',
    change_type     TINYINT     NOT NULL COMMENT '变更类型 1预扣 2确认扣减 3回补',
    change_qty      INT         NOT NULL COMMENT '变更数量',
    available_after INT         NOT NULL COMMENT '变更后可售库存',
    biz_desc        VARCHAR(64) NOT NULL DEFAULT '' COMMENT '业务描述',
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_product (product_id),
    KEY idx_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存流水表';

CREATE TABLE IF NOT EXISTS t_cart_item (
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '购物车明细ID',
    user_id     BIGINT   NOT NULL COMMENT '用户ID',
    product_id  BIGINT   NOT NULL COMMENT '商品ID',
    quantity    INT      NOT NULL DEFAULT 1 COMMENT '数量',
    checked     TINYINT  NOT NULL DEFAULT 1 COMMENT '是否勾选 1是 0否',
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_product (user_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表';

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
-- 唯一索引 (user_id, coupon_id) 防重复领取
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
    KEY idx_user_status (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券表';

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

-- 订单状态流水：全生命周期事件记录，支撑审计追踪与售后判定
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

CREATE TABLE IF NOT EXISTS t_payment (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '支付单ID',
    pay_no           VARCHAR(32)   NOT NULL COMMENT '支付单号（雪花ID）',
    order_no         VARCHAR(32)   NOT NULL COMMENT '订单号（一单一支付单）',
    user_id          BIGINT        NOT NULL COMMENT '用户ID',
    channel          TINYINT       NOT NULL DEFAULT 9 COMMENT '渠道 1支付宝 2微信 3银联 9模拟',
    pay_amount       DECIMAL(10,2) NOT NULL COMMENT '支付金额',
    status           TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1待支付 2支付成功 3支付失败 4已退款',
    channel_trade_no VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '渠道交易号',
    pay_time         DATETIME      NULL COMMENT '支付时间',
    refund_time      DATETIME      NULL COMMENT '退款时间',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (pay_no),
    UNIQUE KEY uk_order_no (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付流水表';

-- 支付回调日志：唯一索引 (channel, channel_trade_no) 是回调幂等的第一道防线，
-- 同一笔渠道交易的回调只允许落库一次
CREATE TABLE IF NOT EXISTS t_payment_callback_log (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
    pay_no           VARCHAR(32)   NOT NULL COMMENT '支付单号',
    channel          TINYINT       NOT NULL COMMENT '渠道',
    channel_trade_no VARCHAR(64)   NOT NULL COMMENT '渠道交易号',
    notify_body      VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '回调原文',
    result           TINYINT       NOT NULL DEFAULT 1 COMMENT '处理结果 1成功 0拒绝',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade (channel, channel_trade_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付回调日志表';

-- 渠道账单（模拟）：生产环境由渠道文件账单导入，用于 T+1 对账
CREATE TABLE IF NOT EXISTS t_channel_bill (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
    channel          TINYINT       NOT NULL COMMENT '渠道',
    channel_trade_no VARCHAR(64)   NOT NULL COMMENT '渠道交易号',
    order_no         VARCHAR(32)   NOT NULL DEFAULT '' COMMENT '订单号',
    amount           DECIMAL(10,2) NOT NULL COMMENT '账单金额',
    bill_date        DATE          NOT NULL COMMENT '账单日期',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade (channel_trade_no),
    KEY idx_bill_date (bill_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='渠道账单表（模拟）';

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

-- 本地消息表（Transactional Outbox）：与业务数据同事务写入，
-- 后台轮询派发，保证"业务成功则消息必达"，是最终一致性的核心
CREATE TABLE IF NOT EXISTS t_outbox (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
    topic           VARCHAR(32)   NOT NULL COMMENT '消息主题',
    biz_key         VARCHAR(64)   NOT NULL COMMENT '业务唯一键（消息去重）',
    payload         VARCHAR(2000) NOT NULL DEFAULT '' COMMENT '消息体 JSON',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0待发送 1发送中 2已消费 3死信',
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

CREATE TABLE IF NOT EXISTS t_recon_task (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '任务ID',
    biz_date    DATE        NOT NULL COMMENT '对账日期',
    task_type   TINYINT     NOT NULL DEFAULT 1 COMMENT '类型 1支付对账',
    total_count INT         NOT NULL DEFAULT 0 COMMENT '核对总笔数',
    diff_count  INT         NOT NULL DEFAULT 0 COMMENT '差异笔数',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态 1进行中 2完成 3失败',
    error_msg   VARCHAR(255) NOT NULL DEFAULT '' COMMENT '失败原因',
    started_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开始时间',
    finished_at DATETIME    NULL COMMENT '完成时间',
    PRIMARY KEY (id),
    KEY idx_biz_date (biz_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对账任务表';

-- 对账差异：diff_type 1平台有渠道无 2渠道有平台无 3金额不一致
CREATE TABLE IF NOT EXISTS t_recon_diff (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'ID',
    task_id          BIGINT        NOT NULL COMMENT '任务ID',
    biz_date         DATE          NOT NULL COMMENT '对账日期',
    biz_key          VARCHAR(64)   NOT NULL COMMENT '业务键（渠道交易号/支付单号）',
    diff_type        TINYINT       NOT NULL COMMENT '差异类型 1平台有渠道无 2渠道有平台无 3金额不一致',
    platform_amount  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '平台侧金额',
    channel_amount   DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '渠道侧金额',
    status           TINYINT       NOT NULL DEFAULT 0 COMMENT '处理状态 0待处理 1已处理',
    handle_remark    VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '处理备注',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对账差异表';
