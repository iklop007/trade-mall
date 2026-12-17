package com.trademall.common.mq.outbox;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 本地消息表 Mapper。
 *
 * 多实例并发安全：claim 带 30s 租约（next_retry_time 推进），
 * 实例崩溃后租约到期可被其他实例重新抢占，避免消息永久卡在"投递中"；
 * markSent/markRetry/markDead 均带 status=1 条件，防止重复处理。
 */
public interface OutboxMapper extends BaseMapper<OutboxMessage> {

    /**
     * 抢占消息：置投递中 + 重试计数 + 租约推进 30s。
     * 返回 1 表示抢占成功。
     */
    @Update("UPDATE t_outbox SET status=1, retry_count=retry_count+1, "
            + "next_retry_time=DATE_ADD(NOW(3), INTERVAL 30 SECOND), updated_at=NOW(3) "
            + "WHERE id=#{id} AND ((status=0 AND next_retry_time<=NOW(3)) OR (status=1 AND next_retry_time<=NOW(3)))")
    int claim(@Param("id") Long id);

    /** 投递成功 */
    @Update("UPDATE t_outbox SET status=2, last_error='', updated_at=NOW(3) WHERE id=#{id} AND status=1")
    int markSent(@Param("id") Long id);

    /** 投递失败：退回待投递 + 指数退避 */
    @Update("UPDATE t_outbox SET status=0, "
            + "next_retry_time=DATE_ADD(NOW(3), INTERVAL #{delaySec} SECOND), "
            + "last_error=#{err}, updated_at=NOW(3) "
            + "WHERE id=#{id} AND status=1")
    int markRetry(@Param("id") Long id, @Param("delaySec") int delaySec, @Param("err") String err);

    /** 超过最大重试：置死信 */
    @Update("UPDATE t_outbox SET status=3, last_error=#{err}, updated_at=NOW(3) WHERE id=#{id} AND status=1")
    int markDead(@Param("id") Long id, @Param("err") String err);

    /** 死信重投（管理端） */
    @Update("UPDATE t_outbox SET status=0, retry_count=0, next_retry_time=NOW(3), last_error=NULL, updated_at=NOW(3) "
            + "WHERE id=#{id} AND status=3")
    int requeue(@Param("id") Long id);
}
