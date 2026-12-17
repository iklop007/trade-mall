package com.trademall.marketing.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.marketing.domain.seckill.SeckillOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface SeckillOrderMapper extends BaseMapper<SeckillOrder> {

    /** bindOrder（G4 内 AT 分支）：绑定订单号，仅未绑定的行可更新（幂等） */
    @Update("UPDATE t_seckill_order SET order_no = #{orderNo} " +
            "WHERE activity_id = #{activityId} AND user_id = #{userId} AND order_no = ''")
    int bindOrder(@Param("activityId") Long activityId, @Param("userId") Long userId,
                  @Param("orderNo") String orderNo);
}
