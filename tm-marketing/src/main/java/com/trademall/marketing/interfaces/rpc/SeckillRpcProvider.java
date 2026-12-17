package com.trademall.marketing.interfaces.rpc;

import com.trademall.api.marketing.SeckillRpcService;
import com.trademall.api.marketing.dto.SeckillActivityDTO;
import com.trademall.common.BizException;
import com.trademall.marketing.application.SeckillAppService;
import com.trademall.marketing.domain.seckill.SeckillActivity;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

/**
 * 秒杀 RPC：bindOrder 为 G4 全局事务内的 AT 分支（交易域经 Dubbo 调用，XID 透传）。
 */
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class SeckillRpcProvider implements SeckillRpcService {

    private final SeckillAppService seckillAppService;

    @Override
    public void bindOrder(Long activityId, Long userId, String orderNo) throws BizException {
        seckillAppService.bindOrder(activityId, userId, orderNo);
    }

    @Override
    public SeckillActivityDTO getActivity(Long activityId) {
        SeckillActivity a = seckillAppService.getActivityRaw(activityId);
        if (a == null) {
            return null;
        }
        SeckillActivityDTO dto = new SeckillActivityDTO();
        dto.setId(a.getId());
        dto.setName(a.getName());
        dto.setProductId(a.getProductId());
        dto.setSeckillPrice(a.getSeckillPrice());
        dto.setStockTotal(a.getStockTotal());
        dto.setStockSold(a.getStockSold());
        dto.setLimitPerUser(a.getLimitPerUser());
        dto.setStartTime(a.getStartTime());
        dto.setEndTime(a.getEndTime());
        dto.setStatus(a.getStatus());
        return dto;
    }
}
