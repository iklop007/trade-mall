package com.trademall.outbox.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.outbox.entity.OutboxMessage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface OutboxMapper extends BaseMapper<OutboxMessage> {

    /** 抢占消息：0待发送 / 1发送中(已到重试时间) -> 1发送中，retry_count+1 */
    @Update("UPDATE t_outbox SET status = 1, retry_count = retry_count + 1 " +
            "WHERE id = #{id} AND (status = 0 OR (status = 1 AND next_retry_time <= NOW()))")
    int claim(@Param("id") Long id);

    /** 消费成功：-> 2已消费 */
    @Update("UPDATE t_outbox SET status = 2 WHERE id = #{id}")
    int markConsumed(@Param("id") Long id);

    /** 消费失败：-> 0待发送，指数退避重试（2^n 秒） */
    @Update("UPDATE t_outbox SET status = 0, next_retry_time = DATE_ADD(NOW(), INTERVAL #{delaySeconds} SECOND), " +
            "last_error = #{error} WHERE id = #{id}")
    int markRetry(@Param("id") Long id, @Param("delaySeconds") Long delaySeconds, @Param("error") String error);

    /** 超过最大重试次数：-> 3死信，人工介入 */
    @Update("UPDATE t_outbox SET status = 3 WHERE id = #{id}")
    int markDead(@Param("id") Long id);

    /** 死信重新投递：-> 0待发送 */
    @Update("UPDATE t_outbox SET status = 0, retry_count = 0, next_retry_time = NOW() " +
            "WHERE id = #{id} AND status = 3")
    int requeue(@Param("id") Long id);
}
