package com.trademall.api.marketing;

import com.trademall.api.marketing.dto.SeckillActivityDTO;
import com.trademall.common.BizException;

/**
 * 秒杀 RPC：
 *  - bindOrder：G4 秒杀建单全局事务内的 AT 分支（绑订单号 + 条件更新销量，全局回滚自动 undo）
 *  - getActivity：跨服务查询活动信息
 */
public interface SeckillRpcService {

    void bindOrder(Long activityId, Long userId, String orderNo) throws BizException;

    SeckillActivityDTO getActivity(Long activityId);
}
