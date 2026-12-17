package com.trademall.cart.infrastructure.rpc;

import com.trademall.api.inventory.InventoryRpcService;
import com.trademall.api.product.ProductRpcService;
import com.trademall.api.product.dto.SkuDTO;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 商品/库存域防腐层（ACL）：购物车展示所需的跨域数据经 Dubbo 获取，
 * 任一查询失败降级空数据（购物车页不因依赖服务故障而不可用）。
 */
@Component
@RequiredArgsConstructor
public class CatalogClient {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private ProductRpcService productRpcService;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private InventoryRpcService inventoryRpcService;

    public List<SkuDTO> listSkus(Collection<Long> productIds) {
        try {
            return productRpcService.listSkus(productIds);
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 加购校验：商品不存在/下架时 BizException 原样上抛给调用方 */
    public void checkOnSale(Long productId) {
        productRpcService.getOnSaleSku(productId);
    }

    public Map<Long, Integer> getAvailableBatch(Collection<Long> productIds) {
        try {
            return inventoryRpcService.getAvailableBatch(productIds);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
