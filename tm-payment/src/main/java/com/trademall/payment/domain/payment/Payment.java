package com.trademall.payment.domain.payment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_payment")
public class Payment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String payNo;

    /** 一单一支付单：唯一索引兜底 */
    private String orderNo;

    private Long userId;

    /** 1支付宝 2微信 3银联 9模拟渠道 */
    private Integer channel;

    private BigDecimal payAmount;

    /** 1待支付 2支付成功 3支付失败 4已退款 */
    private Integer status;

    private String channelTradeNo;

    private LocalDateTime payTime;

    private LocalDateTime refundTime;

    /** 退款单号（微服务新增，G3 TCC 回退依据） */
    private String refundNo;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
