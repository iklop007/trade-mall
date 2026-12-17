package com.trademall.inventory.interfaces.rpc;

import com.trademall.api.inventory.StockRestockTccAction;
import com.trademall.common.BizException;
import com.trademall.inventory.application.tcc.StockRestockAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;

/**
 * 库存退款回补 TCC 资源（G3 退款审核通过）。
 */
@LocalTCC
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class StockRestockTccActionProvider implements StockRestockTccAction {

    private final StockRestockAppService stockRestockAppService;

    @Override
    public boolean restock(BusinessActionContext ctx,
                             @BusinessActionContextParameter(paramName = "orderNo") String orderNo,
                             @BusinessActionContextParameter(paramName = "refundNo") String refundNo) throws BizException {
        return stockRestockAppService.restock(orderNo, refundNo);
    }

    @Override
    public boolean commit(BusinessActionContext ctx) {
        return true;
    }

    @Override
    public boolean cancel(BusinessActionContext ctx) {
        String orderNo = (String) ctx.getActionContext("orderNo");
        return stockRestockAppService.cancel(orderNo);
    }
}
