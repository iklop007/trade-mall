package com.trademall.seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.seckill.entity.SeckillActivity;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface SeckillActivityMapper extends BaseMapper<SeckillActivity> {

    /**
     * 秒杀销量累加（DB 兜底防线）：
     * stock_sold < stock_total 条件更新，Redis 已扣但 DB 不足时拦截，杜绝超卖
     */
    @Update("UPDATE t_seckill_activity SET stock_sold = stock_sold + 1 " +
            "WHERE id = #{id} AND stock_sold < stock_total")
    int incrSold(@Param("id") Long id);

    /** 定时任务推进活动状态：未开始->进行中、进行中->已结束 */
    @Update("UPDATE t_seckill_activity SET status = 1 " +
            "WHERE status = 0 AND start_time <= NOW() AND end_time > NOW()")
    int startActivities();

    @Update("UPDATE t_seckill_activity SET status = 2 " +
            "WHERE status IN (0, 1) AND end_time <= NOW()")
    int endActivities();
}
