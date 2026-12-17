package com.trademall.trade.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.trade.domain.fulfillment.Fulfillment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface FulfillmentMapper extends BaseMapper<Fulfillment> {

    /** 物流签收：履约单 2 -> 3 */
    @Update("UPDATE t_fulfillment SET status = 3, sign_time = NOW() WHERE order_no = #{orderNo} AND status = 2")
    int markSigned(@Param("orderNo") String orderNo);
}
