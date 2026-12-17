package com.trademall.api.inventory;

import com.trademall.api.inventory.dto.StockDTO;

import java.util.Collection;
import java.util.Map;

/**
 * 库存中心 RPC（只读查询；写操作一律走 TCC Action，避免绕过台账状态机）
 */
public interface InventoryRpcService {

    StockDTO getStock(Long productId);

    /** 批量查可售库存（商品列表/购物车展示用，Redis 优先、DB 兜底） */
    Map<Long, Integer> getAvailableBatch(Collection<Long> productIds);
}
