package com.trademall.payment.domain.recon;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_recon_task")
public class ReconTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private LocalDate bizDate;

    /** 1支付对账 */
    private Integer taskType;

    private Integer totalCount;

    private Integer diffCount;

    /** 1进行中 2完成 3失败 */
    private Integer status;

    private String errorMsg;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}
