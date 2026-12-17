package com.trademall.marketing.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.marketing.domain.seckill.SeckillActivity;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface SeckillActivityMapper extends BaseMapper<SeckillActivity> {

    /** DB 兜底销量：stock_sold < stock_total 条件更新（防超卖最后一道防线） */
    @Update("UPDATE t_seckill_activity SET stock_sold = stock_sold + 1 " +
            "WHERE id = #{id} AND stock_sold < stock_total")
    int incrSold(@Param("id") Long id);

    /** 活动状态推进：未开始 -> 进行中 */
    @Update("UPDATE t_seckill_activity SET status = 1 WHERE status = 0 AND start_time <= NOW() AND end_time > NOW()")
    int startActivities();

    /** 活动状态推进：进行中 -> 已结束 */
    @Update("UPDATE t_seckill_activity SET status = 2 WHERE status = 1 AND end_time <= NOW()")
    int endActivities();
}
