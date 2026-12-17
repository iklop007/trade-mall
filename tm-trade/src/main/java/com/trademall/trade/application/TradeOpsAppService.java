package com.trademall.trade.application;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.trade.dto.AdminOverviewDTO;
import com.trademall.common.mq.outbox.OutboxMapper;
import com.trademall.common.mq.outbox.OutboxMessage;
import com.trademall.trade.infrastructure.chaos.TradeChaosState;
import com.trademall.trade.infrastructure.persistence.mapper.OrderMapper;
import com.trademall.trade.infrastructure.persistence.mapper.RefundMapper;
import com.trademall.trade.infrastructure.rpc.OpsFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 运营 Ops 应用服务：本域统计 + payment/marketing Ops 聚合（单项失败降级）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeOpsAppService {

    private final OrderMapper orderMapper;
    private final RefundMapper refundMapper;
    private final OutboxMapper outboxMapper;
    private final OpsFacade opsFacade;
    private final TradeChaosState chaosState;

    public AdminOverviewDTO overview() {
        AdminOverviewDTO dto = new AdminOverviewDTO();
        dto.setTodayOrders(orderMapper.countTodayOrders());
        dto.setWaitPayOrders(orderMapper.countWaitPayOrders());
        dto.setPendingRefunds(refundMapper.countPendingRefunds());
        dto.setTodayPayAmount(opsFacade.todayPayAmount());
        dto.setOpenDiffs(opsFacade.countOpenDiffs());
        dto.setCouponPending(opsFacade.countCouponPending());
        long localDead = outboxMapper.selectCount(new QueryWrapper<OutboxMessage>().eq("status", 3));
        long paymentDead = opsFacade.listPaymentDeadOutbox().size();
        long marketingDead = opsFacade.listMarketingDeadOutbox().size();
        dto.setDeadMessages(localDead + paymentDead + marketingDead);
        return dto;
    }

    public List<DeadMessageDTO> listDeadOutbox() {
        List<DeadMessageDTO> all = new ArrayList<>();
        all.addAll(toDTO(outboxMapper.selectList(new QueryWrapper<OutboxMessage>()
                .eq("status", 3).orderByDesc("id").last("LIMIT 50"))));
        all.addAll(opsFacade.listPaymentDeadOutbox());
        all.addAll(opsFacade.listMarketingDeadOutbox());
        all.sort((a, b) -> Long.compare(b.getId(), a.getId()));
        return all;
    }

    /** 死信重投：依次尝试 trade → payment → marketing，全部 0 行抛业务异常 */
    public int requeueOutbox(Long id) {
        if (outboxMapper.requeue(id) > 0) {
            return 1;
        }
        if (opsFacade.requeuePaymentOutbox(id) > 0) {
            return 1;
        }
        if (opsFacade.requeueMarketingOutbox(id) > 0) {
            return 1;
        }
        throw new com.trademall.common.BizException(com.trademall.common.ResultCode.BIZ_ERROR,
                "消息不存在或非死信状态");
    }

    public ChaosStatusDTO chaosStatus() {
        ChaosStatusDTO dto = new ChaosStatusDTO();
        dto.setTradeCreateFailAfterReserve(chaosState.isCreateFailAfterReserve());
        return opsFacade.aggregateChaos(dto);
    }

    public void resetChaos() {
        chaosState.reset();
        opsFacade.resetRemoteChaos();
    }

    public void setTradeChaos(boolean createFailAfterReserve) {
        chaosState.setCreateFailAfterReserve(createFailAfterReserve);
    }

    private List<DeadMessageDTO> toDTO(List<OutboxMessage> messages) {
        return messages.stream().map(m -> {
            DeadMessageDTO dto = new DeadMessageDTO();
            dto.setId(m.getId());
            dto.setTopic(m.getTopic());
            dto.setBizKey(m.getBizKey());
            dto.setPayload(m.getPayload());
            dto.setStatus(m.getStatus());
            dto.setRetryCount(m.getRetryCount());
            dto.setMaxRetry(m.getMaxRetry());
            dto.setNextRetryTime(m.getNextRetryTime());
            dto.setLastError(m.getLastError());
            dto.setCreatedAt(m.getCreatedAt());
            dto.setUpdatedAt(m.getUpdatedAt());
            return dto;
        }).toList();
    }
}
