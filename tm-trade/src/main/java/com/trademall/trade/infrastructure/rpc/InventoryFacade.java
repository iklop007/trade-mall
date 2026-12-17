package com.trademall.trade.infrastructure.rpc;

import com.trademall.api.inventory.InventoryRpcService;
import com.trademall.api.inventory.StockConfirmTccAction;
import com.trademall.api.inventory.StockReserveTccAction;
import com.trademall.api.inventory.StockRestockTccAction;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 库存域防腐层（ACL）：TCC 资源与只读查询的 Dubbo 引用集中于此。
 * 注意 retries=0 —— 全局事务/TCC 禁止隐式重试，幂等由服务端保证。
 */
@Component
@RequiredArgsConstructor
public class InventoryFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private InventoryRpcService inventoryRpcService;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private StockReserveTccAction stockReserveTccAction;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private StockConfirmTccAction stockConfirmTccAction;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private StockRestockTccAction stockRestockTccAction;

    public InventoryRpcService query() {
        return inventoryRpcService;
    }

    public StockReserveTccAction reserve() {
        return stockReserveTccAction;
    }

    public StockConfirmTccAction confirm() {
        return stockConfirmTccAction;
    }

    public StockRestockTccAction restock() {
        return stockRestockTccAction;
    }
}
