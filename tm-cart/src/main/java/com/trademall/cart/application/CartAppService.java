package com.trademall.cart.application;

import com.trademall.api.product.dto.SkuDTO;
import com.trademall.cart.domain.CartItem;
import com.trademall.cart.domain.CartItemRepository;
import com.trademall.cart.infrastructure.rpc.CatalogClient;
import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 购物车应用服务：商品信息与库存经 Dubbo 批量获取（一次 RPC 一批），
 * 任一依赖服务失败降级空数据，购物车页不因依赖故障不可用。
 */
@Service
@RequiredArgsConstructor
public class CartAppService {

    private final CartItemRepository cartItemRepository;
    private final CatalogClient catalogClient;

    /** 购物车展示 VO（字段与旧单体一致，前端零改动） */
    public static class CartItemVO {
        public Long id;
        public Long productId;
        public String title;
        public String subtitle;
        public String image;
        public BigDecimal price;
        public BigDecimal originalPrice;
        public Integer quantity;
        public Integer checked;
        public Integer availableStock;
        public BigDecimal subtotal;
    }

    public List<CartItemVO> list(Long userId) {
        List<CartItem> items = cartItemRepository.listByUser(userId);
        List<Long> productIds = items.stream().map(CartItem::getProductId).distinct().toList();
        Map<Long, SkuDTO> skuMap = catalogClient.listSkus(productIds).stream()
                .collect(Collectors.toMap(SkuDTO::getId, Function.identity()));
        Map<Long, Integer> stockMap = catalogClient.getAvailableBatch(productIds);
        return items.stream().map(item -> toVO(item, skuMap.get(item.getProductId()), stockMap)).toList();
    }

    private CartItemVO toVO(CartItem item, SkuDTO sku, Map<Long, Integer> stockMap) {
        CartItemVO vo = new CartItemVO();
        vo.id = item.getId();
        vo.productId = item.getProductId();
        vo.quantity = item.getQuantity();
        vo.checked = item.getChecked();
        if (sku != null) {
            vo.title = sku.getTitle();
            vo.subtitle = sku.getSubtitle();
            vo.image = sku.getMainImage();
            vo.price = sku.getPrice();
            vo.originalPrice = sku.getOriginalPrice();
        }
        vo.availableStock = stockMap.getOrDefault(item.getProductId(), 0);
        vo.subtotal = (vo.price == null ? BigDecimal.ZERO : vo.price)
                .multiply(BigDecimal.valueOf(item.getQuantity()));
        return vo;
    }

    public void add(Long userId, Long productId, Integer quantity) {
        // 商品校验下沉到商品中心（不存在/下架 → BizException 原样上抛）
        catalogClient.checkOnSale(productId);
        // 唯一索引 (user_id, product_id) 兜底，重复加购改为数量累加
        CartItem existing = cartItemRepository.findByUserAndProduct(userId, productId);
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + quantity);
            cartItemRepository.update(existing);
        } else {
            CartItem item = new CartItem();
            item.setUserId(userId);
            item.setProductId(productId);
            item.setQuantity(quantity);
            item.setChecked(1);
            cartItemRepository.insert(item);
        }
    }

    public void updateQuantity(Long userId, Long cartItemId, Integer quantity) {
        if (quantity == null || quantity < 1 || quantity > 99) {
            throw new BizException(ResultCode.PARAM_ERROR, "数量不合法");
        }
        CartItem item = checkOwner(userId, cartItemId);
        item.setQuantity(quantity);
        cartItemRepository.update(item);
    }

    public void updateChecked(Long userId, Long cartItemId, Integer checked) {
        CartItem item = checkOwner(userId, cartItemId);
        item.setChecked(checked == 1 ? 1 : 0);
        cartItemRepository.update(item);
    }

    public void remove(Long userId, Long cartItemId) {
        CartItem item = checkOwner(userId, cartItemId);
        cartItemRepository.deleteById(item.getId());
    }

    /** 结算读取（RPC）：归属校验，防止跨用户操作他人购物车 */
    public List<CartItem> listForCheckout(Long userId, Collection<Long> cartItemIds) {
        List<CartItem> items = cartItemRepository.findByIdsForCheckout(userId, cartItemIds);
        if (items.size() != cartItemIds.size()) {
            throw new BizException(ResultCode.BIZ_ERROR, "购物车数据异常");
        }
        return items;
    }

    /** 下单成功后清理（RPC，事务外 best-effort） */
    public int removeByIds(Long userId, Collection<Long> cartItemIds) {
        return cartItemRepository.deleteByIds(userId, cartItemIds);
    }

    private CartItem checkOwner(Long userId, Long cartItemId) {
        CartItem item = cartItemRepository.findById(cartItemId);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "购物车记录不存在");
        }
        return item;
    }
}
