package com.trademall.trade.domain.shared;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用幂等记录：唯一索引 (biz_type, biz_key) 是幂等的最后一道防线，
 * 即使 Redis token 丢失/失效，重复请求也会被数据库唯一索引拦截。
 */
@Data
@TableName("t_idempotency")
public class IdempotencyRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String bizType;

    private String bizKey;

    private String orderNo;

    /** 幂等命中时直接返回的结果 */
    private String result;

    private LocalDateTime createdAt;
}
