package com.trademall.api.inventory;

import com.trademall.common.BizException;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;
import org.apache.seata.rm.tcc.api.TwoPhaseBusinessAction;

/**
 * 库存确认扣减 TCC 资源（G2 支付回调入账）：
 * try 台账 RESERVED→CONFIRMED + 库存 locked→已售；cancel 逆迁移（CONFIRMED→RESERVED）。
 * 与 G1 的 stockReserve 是两个独立全局事务的分支，靠台账 orderNo 唯一键衔接。
 */
@LocalTCC
public interface StockConfirmTccAction {

    @TwoPhaseBusinessAction(name = "stockConfirm", commitMethod = "commit", rollbackMethod = "cancel", useTCCFence = true)
    boolean confirm(BusinessActionContext ctx,
                    @BusinessActionContextParameter(paramName = "orderNo") String orderNo) throws BizException;

    boolean commit(BusinessActionContext ctx);

    boolean cancel(BusinessActionContext ctx);
}
