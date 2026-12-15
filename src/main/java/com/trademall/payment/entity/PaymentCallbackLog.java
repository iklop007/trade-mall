package com.trademall.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 支付回调日志：唯一索引 (channel, channel_trade_no) 是回调幂等第一道防线，
 * 同一笔渠道交易的重复回调只落库一次。
 */
@Data
@TableName("t_payment_callback_log")
public class PaymentCallbackLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String payNo;

    private Integer channel;

    private String channelTradeNo;

    /** 回调原文，便于事后审计与资损排查 */
    private String notifyBody;

    /** 1成功 0拒绝 */
    private Integer result;

    private LocalDateTime createdAt;
}
