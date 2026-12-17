package com.trademall.api.inventory;

import com.trademall.common.BizException;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;
import org.apache.seata.rm.tcc.api.TwoPhaseBusinessAction;

/**
 * 库存退款回补 TCC 资源（G3 退款审核通过）：
 * try 台账 CONFIRMED→RESTOCKED + available/total 回补；cancel 逆迁移（RESTOCKED→CONFIRMED）。
 */
@LocalTCC
public interface StockRestockTccAction {

    @TwoPhaseBusinessAction(name = "stockRestock", commitMethod = "commit", rollbackMethod = "cancel", useTCCFence = true)
    boolean restock(BusinessActionContext ctx,
                    @BusinessActionContextParameter(paramName = "orderNo") String orderNo,
                    @BusinessActionContextParameter(paramName = "refundNo") String refundNo) throws BizException;

    boolean commit(BusinessActionContext ctx);

    boolean cancel(BusinessActionContext ctx);
}
