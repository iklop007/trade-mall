package com.trademall.trade.interfaces.rpc;

import com.trademall.api.trade.TradeRpcService;
import com.trademall.api.trade.dto.AutoRefundCmd;
import com.trademall.api.trade.dto.MarkPaidResult;
import com.trademall.api.trade.dto.OrderBriefDTO;
import com.trademall.api.trade.dto.OrderStateDTO;
import com.trademall.common.BizException;
import com.trademall.trade.application.local.OrderStateLocalService;
import com.trademall.trade.application.local.RefundLocalService;
import com.trademall.trade.domain.order.Order;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

/**
 * 交易中心 RPC：markOrderPaid/createAutoRefund 在全局事务内被调用时构成 AT 分支
 * （XID 经 dubbo-filter-seata 透传，全局回滚自动 undo）。
 */
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class TradeRpcProvider implements TradeRpcService {

    private final OrderStateLocalService orderStateLocalService;
    private final RefundLocalService refundLocalService;

    @Override
    public MarkPaidResult markOrderPaid(String orderNo, String payNo) throws BizException {
        return orderStateLocalService.markOrderPaid(orderNo, payNo);
    }

    @Override
    public OrderStateDTO getOrderState(String orderNo) {
        Order order = orderStateLocalService.getByOrderNo(orderNo);
        if (order == null) {
            return null;
        }
        OrderStateDTO dto = new OrderStateDTO();
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setStatus(order.getStatus());
        dto.setPayAmount(order.getPayAmount());
        dto.setCloseTime(order.getCloseTime());
        return dto;
    }

    @Override
    public OrderBriefDTO getOrderBrief(String orderNo) {
        Order order = orderStateLocalService.getByOrderNo(orderNo);
        if (order == null) {
            return null;
        }
        OrderBriefDTO dto = new OrderBriefDTO();
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setStatus(order.getStatus());
        dto.setPayAmount(order.getPayAmount());
        dto.setSource(order.getSource());
        return dto;
    }

    @Override
    public int createAutoRefund(AutoRefundCmd cmd) throws BizException {
        return refundLocalService.createAutoRefund(cmd);
    }
}
