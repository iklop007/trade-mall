package com.trademall.inventory.interfaces.rpc;

import com.trademall.api.inventory.StockReserveTccAction;
import com.trademall.api.inventory.dto.StockItemDTO;
import com.trademall.common.BizException;
import com.trademall.inventory.application.tcc.StockReserveAppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.apache.seata.rm.tcc.api.BusinessActionContext;
import org.apache.seata.rm.tcc.api.BusinessActionContextParameter;
import org.apache.seata.rm.tcc.api.LocalTCC;

import java.util.List;

/**
 * 库存预扣 TCC 资源（Dubbo 暴露）。confirm 为业务空操作：try 本地事务已推进到终态，
 * fence（tcc_fence_log）保证 confirm/cancel 幂等与防悬挂/空回滚。
 */
@Slf4j
@LocalTCC
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class StockReserveTccActionProvider implements StockReserveTccAction {

    private final StockReserveAppService stockReserveAppService;

    @Override
    public boolean reserve(BusinessActionContext ctx,
                            @BusinessActionContextParameter(paramName = "orderNo") String orderNo,
                            List<StockItemDTO> items,
                           String bizDesc) throws BizException {
        return stockReserveAppService.reserve(orderNo, items, bizDesc);
    }

    @Override
    public boolean commit(BusinessActionContext ctx) {
        return true;
    }

    @Override
    public boolean cancel(BusinessActionContext ctx) {
        String orderNo = (String) ctx.getActionContext("orderNo");
        log.warn("stockReserve.cancel 被调用 xid={} actionContext={} orderNo={}",
                ctx == null ? "null" : ctx.getXid(),
                ctx == null ? "null" : ctx.getActionContext(), orderNo);
        return stockReserveAppService.cancel(orderNo);
    }
}
