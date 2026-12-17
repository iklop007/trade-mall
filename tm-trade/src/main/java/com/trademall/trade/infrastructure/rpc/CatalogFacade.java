package com.trademall.trade.infrastructure.rpc;

import com.trademall.api.cart.CartRpcService;
import com.trademall.api.cart.dto.CartItemDTO;
import com.trademall.api.product.ProductRpcService;
import com.trademall.api.product.dto.SkuDTO;
import com.trademall.common.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品/购物车域防腐层（ACL）：下单组装购买项的跨域数据来源。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogFacade {

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private ProductRpcService productRpcService;

    @DubboReference(version = "1.0.0", check = false, retries = 0, timeout = 5000)
    private CartRpcService cartRpcService;

    /** 结算读取（归属校验在购物车中心，BizException 原样上抛） */
    public List<CartItemDTO> listForCheckout(Long userId, Collection<Long> cartItemIds) throws BizException {
        return cartRpcService.listForCheckout(userId, cartItemIds);
    }

    /** 下单成功后清理购物车（事务外 best-effort） */
    public void removeCartItems(Long userId, Collection<Long> cartItemIds) {
        if (cartItemIds == null || cartItemIds.isEmpty()) {
            return;
        }
        try {
            cartRpcService.removeByIds(userId, cartItemIds);
        } catch (Exception e) {
            log.warn("购物车清理失败（best-effort，用户可手动清理） userId={}", userId, e);
        }
    }

    public SkuDTO getOnSaleSku(Long productId) throws BizException {
        return productRpcService.getOnSaleSku(productId);
    }

    public Map<Long, SkuDTO> listSkus(Collection<Long> productIds) {
        try {
            return productRpcService.listSkus(productIds).stream()
                    .collect(Collectors.toMap(SkuDTO::getId, Function.identity()));
        } catch (Exception e) {
            log.warn("商品批量查询降级", e);
            return Map.of();
        }
    }
}
