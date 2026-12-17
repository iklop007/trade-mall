package com.trademall.marketing.interfaces.rpc;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.api.common.ChaosStatusDTO;
import com.trademall.api.common.DeadMessageDTO;
import com.trademall.api.marketing.MarketingOpsRpcService;
import com.trademall.common.mq.outbox.OutboxMapper;
import com.trademall.common.mq.outbox.OutboxMessage;
import com.trademall.marketing.domain.coupon.UserCoupon;
import com.trademall.marketing.infrastructure.chaos.MarketingChaosState;
import com.trademall.marketing.infrastructure.persistence.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.List;

/**
 * 营销中心 Ops RPC（管理端聚合用）
 */
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class MarketingOpsRpcProvider implements MarketingOpsRpcService {

    private final UserCouponMapper userCouponMapper;
    private final OutboxMapper outboxMapper;
    private final MarketingChaosState chaosState;

    @Override
    public long countCouponPending() {
        return userCouponMapper.selectCount(new QueryWrapper<UserCoupon>().eq("status", 1));
    }

    @Override
    public long countDeadOutbox() {
        return outboxMapper.selectCount(new QueryWrapper<OutboxMessage>().eq("status", 3));
    }

    @Override
    public List<DeadMessageDTO> listDeadOutbox() {
        return outboxMapper.selectList(new QueryWrapper<OutboxMessage>()
                        .eq("status", 3).orderByDesc("id").last("LIMIT 50"))
                .stream().map(m -> toDTO(m)).toList();
    }

    @Override
    public int requeueOutbox(Long id) {
        return outboxMapper.requeue(id);
    }

    @Override
    public ChaosStatusDTO getChaos() {
        ChaosStatusDTO dto = new ChaosStatusDTO();
        dto.setCouponFail(chaosState.isCouponFail());
        return dto;
    }

    @Override
    public void setCouponChaos(boolean fail) {
        chaosState.setCouponFail(fail);
    }

    @Override
    public void resetChaos() {
        chaosState.reset();
    }

    private DeadMessageDTO toDTO(OutboxMessage m) {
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
    }
}
