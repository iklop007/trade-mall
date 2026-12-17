package com.trademall.payment.domain.recon;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_recon_diff")
public class ReconDiff {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private LocalDate bizDate;

    private String bizKey;

    /** 1平台有渠道无 2渠道有平台无 3金额不一致 */
    private Integer diffType;

    private BigDecimal platformAmount;

    private BigDecimal channelAmount;

    /** 0待处理 1已处理 */
    private Integer status;

    private String handleRemark;

    private LocalDateTime createdAt;
}
