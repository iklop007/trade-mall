package com.trademall.api.product;

import com.trademall.api.product.dto.SkuDTO;
import com.trademall.common.BizException;

import java.util.Collection;
import java.util.List;

/**
 * 商品中心 RPC：跨服务只读契约。
 * 下单/秒杀建单前校验商品，价格与标题以本服务为准（防篡改）。
 */
public interface ProductRpcService {

    /**
     * 查询在售商品（下单校验用）。
     * @throws BizException 商品不存在或已下架
     */
    SkuDTO getOnSaleSku(Long productId) throws BizException;

    /** 批量查询商品（不校验上架状态） */
    List<SkuDTO> listSkus(Collection<Long> productIds);
}
