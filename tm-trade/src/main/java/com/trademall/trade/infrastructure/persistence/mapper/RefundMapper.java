package com.trademall.trade.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.trade.domain.refund.Refund;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface RefundMapper extends BaseMapper<Refund> {

    /** 状态流转：条件更新（拒绝等场景） */
    @Update("UPDATE t_refund SET status = #{toStatus}, audit_remark = #{remark} " +
            "WHERE refund_no = #{refundNo} AND status = #{fromStatus}")
    int updateStatus(@Param("refundNo") String refundNo, @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus, @Param("remark") String remark);

    /** 退款成功（G3 本地分支：1 -> 4，带退款时间） */
    @Update("UPDATE t_refund SET status = 4, refund_time = NOW(), audit_remark = #{remark} " +
            "WHERE refund_no = #{refundNo} AND status = 1")
    int markRefundSuccess(@Param("refundNo") String refundNo, @Param("remark") String remark);

    /** 待审核退款数（运营总览） */
    @Select("SELECT COUNT(*) FROM t_refund WHERE status = 1")
    long countPendingRefunds();
}
