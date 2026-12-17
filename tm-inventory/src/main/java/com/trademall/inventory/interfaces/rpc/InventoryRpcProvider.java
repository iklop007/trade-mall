package com.trademall.inventory.interfaces.rpc;

import com.trademall.api.inventory.InventoryRpcService;
import com.trademall.api.inventory.dto.StockDTO;
import com.trademall.inventory.domain.Stock;
import com.trademall.inventory.infrastructure.cache.RedisStockCacheAdapter;
import com.trademall.inventory.infrastructure.persistence.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * 库存中心 RPC（只读查询；写操作一律走 TCC Action）
 */
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class InventoryRpcProvider implements InventoryRpcService {

    private final StockMapper stockMapper;
    private final RedisStockCacheAdapter cacheAdapter;

    @Override
    public StockDTO getStock(Long productId) {
        Stock s = stockMapper.selectById(productId);
        if (s == null) {
            return null;
        }
        StockDTO dto = new StockDTO();
        dto.setProductId(s.getProductId());
        dto.setTotalStock(s.getTotalStock());
        dto.setAvailableStock(s.getAvailableStock());
        dto.setLockedStock(s.getLockedStock());
        return dto;
    }

    @Override
    public Map<Long, Integer> getAvailableBatch(Collection<Long> productIds) {
        Map<Long, Integer> result = new HashMap<>();
        for (Long productId : productIds) {
            Integer available = cacheAdapter.getAvailable(productId);
            if (available == null) {
                // 缓存缺失：DB 兜底并回填
                Stock stock = stockMapper.selectById(productId);
                available = stock == null ? 0 : stock.getAvailableStock();
                if (stock != null) {
                    cacheAdapter.warmup(stock);
                }
            }
            result.put(productId, available);
        }
        return result;
    }
}
