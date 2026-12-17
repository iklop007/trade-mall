-- tm_product 商品目录库（幂等，可重复执行）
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
