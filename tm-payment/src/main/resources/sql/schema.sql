-- tm_payment 支付库（幂等，可重复执行）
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
    refund_no        VARCHAR(32)   NULL COMMENT '退款单号（G3 TCC 回退依据）',
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (pay_no),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_refund_no (refund_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付流水表';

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
    UNIQUE KEY uk_biz_date_type (biz_date, task_type),
    KEY idx_biz_date (biz_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对账任务表';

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

-- Seata TCC 防悬挂/幂等 fence 表（PaymentRefundTccAction useTCCFence=true 必建）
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

-- Seata AT undo_log（G2/G2b/G3 本地写均为 AT 分支）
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
