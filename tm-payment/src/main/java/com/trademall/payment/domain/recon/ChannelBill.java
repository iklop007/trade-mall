package com.trademall.payment.domain.recon;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 渠道账单（模拟）：生产环境为渠道下发的对账文件导入结果，是 T+1 对账的"他方"数据源。
 */
@Data
@TableName("t_channel_bill")
public class ChannelBill {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer channel;

    private String channelTradeNo;

    private String orderNo;

    private BigDecimal amount;

    private LocalDate billDate;

    private LocalDateTime createdAt;
}
