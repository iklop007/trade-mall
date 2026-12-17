package com.trademall.product.infrastructure.rpc;

import com.trademall.api.inventory.InventoryRpcService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;

/**
 * 库存域防腐层（ACL）：商品列表/详情所需的可售库存经 Dubbo 批量获取，
 * RPC 失败降级 0（列表仍可用，库存数据暂缺由库存中心恢复后自愈）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryClient {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private InventoryRpcService inventoryRpcService;

    public Map<Long, Integer> getAvailableBatch(Collection<Long> productIds) {
        try {
            return inventoryRpcService.getAvailableBatch(productIds);
        } catch (Exception e) {
            log.warn("库存中心查询降级（RPC 失败）: {}", e.getMessage());
            return Map.of();
        }
    }
}
