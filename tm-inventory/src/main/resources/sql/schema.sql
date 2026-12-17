-- tm_inventory 库存库（幂等，可重复执行）
-- 库存表：available=可售，locked=预扣（待支付），total=available+locked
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
    change_type     TINYINT     NOT NULL COMMENT '变更类型 1预扣 2确认扣减 3回补 4确认回退 5退款回补回退',
    change_qty      INT         NOT NULL COMMENT '变更数量',
    available_after INT         NOT NULL COMMENT '变更后可售库存',
    biz_desc        VARCHAR(64) NOT NULL DEFAULT '' COMMENT '业务描述',
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_product (product_id),
    KEY idx_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存流水表';

-- 库存预占台账：TCC 业务资源句柄，跨全局事务（G1 预扣 → G2 确认 → G3 退款回补）衔接的唯一事实
CREATE TABLE IF NOT EXISTS t_stock_reservation (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'ID',
    order_no    VARCHAR(32) NOT NULL COMMENT '订单号（跨全局事务业务键）',
    product_id  BIGINT      NOT NULL COMMENT '商品ID',
    quantity    INT         NOT NULL COMMENT '数量',
    status      TINYINT     NOT NULL COMMENT '1=RESERVED 2=CONFIRMED 3=RELEASED(关单释放) 4=CANCELLED(G1回滚释放) 5=RESTOCKED(退款回补)',
    biz_desc    VARCHAR(64) NOT NULL DEFAULT '' COMMENT '业务描述',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_product (order_no, product_id),
    KEY idx_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存预占台账';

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

-- Seata AT 模式 undo_log（本服务无 AT 分支，预留混用）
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

-- ShedLock 分布式锁表（定时任务多实例互斥）
CREATE TABLE IF NOT EXISTS shedlock (
    name       VARCHAR(64)  NOT NULL,
    lock_until TIMESTAMP(3) NOT NULL,
    locked_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    locked_by  VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ShedLock 分布式锁表';
