package com.trademall.api.trade;

import com.trademall.api.trade.dto.AutoRefundCmd;
import com.trademall.api.trade.dto.MarkPaidResult;
import com.trademall.api.trade.dto.OrderBriefDTO;
import com.trademall.api.trade.dto.OrderStateDTO;
import com.trademall.common.BizException;

/**
 * 交易中心 RPC：
 *  - markOrderPaid/createAutoRefund 在全局事务内被调用时构成 AT 分支（XID 经 dubbo-filter-seata 透传）
 *  - getOrderState/getOrderBrief 为跨服务只读查询
 */
public interface TradeRpcService {

    /** 订单支付入账（10→20 条件更新 + 事件流水），全局事务内的 AT 分支 */
    MarkPaidResult markOrderPaid(String orderNo, String payNo) throws BizException;

    /** 订单状态摘要；不存在返回 null */
    OrderStateDTO getOrderState(String orderNo);

    /** 订单摘要（支付校验用）；不存在返回 null */
    OrderBriefDTO getOrderBrief(String orderNo);

    /**
     * 自动退款（G2b 内 AT 分支）：校验订单已关闭后插入成功态退款单。
     * refundNo 唯一键幂等。
     */
    int createAutoRefund(AutoRefundCmd cmd) throws BizException;
}
