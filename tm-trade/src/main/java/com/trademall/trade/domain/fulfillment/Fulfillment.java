package com.trademall.trade.domain.fulfillment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 履约发货单：生产环境由仓库 WMS 系统回传，此处为模拟履约
 */
@Data
@TableName("t_fulfillment")
public class Fulfillment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String shipNo;

    private String orderNo;

    private String logisticsCompany;

    private String logisticsNo;

    /** 2已发货 3已签收 */
    private Integer status;

    private LocalDateTime shipTime;

    private LocalDateTime signTime;

    private LocalDateTime createdAt;
}
