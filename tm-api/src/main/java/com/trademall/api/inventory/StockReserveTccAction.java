package com.trademall.api.inventory;

import com.trademall.api.inventory.dto.StockItemDTO;
import com.trademall.common.BizException;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;
import org.apache.seata.rm.tcc.api.TwoPhaseBusinessAction;

import java.util.List;

/**
 * 库存预扣 TCC 资源（G1 下单 / G4 秒杀建单）：
 * try 预扣（available→locked + 台账 RESERVED + 流水），cancel 回补释放。
 * confirm 为业务空操作（try 本地事务已推进到终态），由 fence 保证幂等。
 */
@LocalTCC
public interface StockReserveTccAction {

    @TwoPhaseBusinessAction(name = "stockReserve", commitMethod = "commit", rollbackMethod = "cancel", useTCCFence = true)
    boolean reserve(BusinessActionContext ctx,
                    @BusinessActionContextParameter(paramName = "orderNo") String orderNo,
                    List<StockItemDTO> items,
                    String bizDesc) throws BizException;

    boolean commit(BusinessActionContext ctx);

    boolean cancel(BusinessActionContext ctx);
}
