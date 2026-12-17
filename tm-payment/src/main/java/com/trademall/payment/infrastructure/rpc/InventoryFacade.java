package com.trademall.payment.infrastructure.rpc;

import com.trademall.api.inventory.StockConfirmTccAction;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 库存域防腐层（ACL）：G2 支付入账的库存确认 TCC 分支。
 */
@Component
@RequiredArgsConstructor
public class InventoryFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private StockConfirmTccAction stockConfirmTccAction;

    public StockConfirmTccAction confirm() {
        return stockConfirmTccAction;
    }
}
