package com.trademall.fulfillment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.fulfillment.entity.Fulfillment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface FulfillmentMapper extends BaseMapper<Fulfillment> {

    /** 签收：2 -> 3 */
    @Update("UPDATE t_fulfillment SET status = 3, sign_time = NOW() " +
            "WHERE order_no = #{orderNo} AND status = 2")
    int markSigned(@Param("orderNo") String orderNo);
}
