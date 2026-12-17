package com.trademall.inventory.interfaces.rpc;

import com.trademall.api.inventory.StockConfirmTccAction;
import com.trademall.common.BizException;
import com.trademall.inventory.application.tcc.StockConfirmAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;

/**
 * 库存确认扣减 TCC 资源（G2 支付回调入账）。
 */
@LocalTCC
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class StockConfirmTccActionProvider implements StockConfirmTccAction {

    private final StockConfirmAppService stockConfirmAppService;

    @Override
    public boolean confirm(BusinessActionContext ctx,
                            @BusinessActionContextParameter(paramName = "orderNo") String orderNo) throws BizException {
        return stockConfirmAppService.confirm(orderNo);
    }

    @Override
    public boolean commit(BusinessActionContext ctx) {
        return true;
    }

    @Override
    public boolean cancel(BusinessActionContext ctx) {
        String orderNo = (String) ctx.getActionContext("orderNo");
        return stockConfirmAppService.cancel(orderNo);
    }
}
