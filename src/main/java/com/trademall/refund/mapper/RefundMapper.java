package com.trademall.refund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.refund.entity.Refund;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface RefundMapper extends BaseMapper<Refund> {

    /** 状态流转：条件更新 */
    @Update("UPDATE t_refund SET status = #{toStatus}, audit_remark = #{remark} " +
            "WHERE refund_no = #{refundNo} AND status = #{fromStatus}")
    int updateStatus(@Param("refundNo") String refundNo, @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus, @Param("remark") String remark);

    /** 退款成功（带退款时间） */
    @Update("UPDATE t_refund SET status = 4, refund_time = NOW(), audit_remark = #{remark} " +
            "WHERE refund_no = #{refundNo} AND status = 2")
    int markRefundSuccess(@Param("refundNo") String refundNo, @Param("remark") String remark);
}
