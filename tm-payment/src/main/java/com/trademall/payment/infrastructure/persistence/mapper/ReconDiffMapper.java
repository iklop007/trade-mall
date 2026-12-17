package com.trademall.payment.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.payment.domain.recon.ReconDiff;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ReconDiffMapper extends BaseMapper<ReconDiff> {

    @Update("UPDATE t_recon_diff SET status = 1, handle_remark = #{remark} " +
            "WHERE id = #{id} AND status = 0")
    int markHandled(@Param("id") Long id, @Param("remark") String remark);
}
