package com.trademall.trade.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.trade.domain.shared.IdempotencyRecord;

public interface IdempotencyMapper extends BaseMapper<IdempotencyRecord> {
}
