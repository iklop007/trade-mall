package com.trademall.cart;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.cart.entity.CartItem;
import com.trademall.cart.mapper.CartItemMapper;
import com.trademall.common.BizException;
import com.trademall.common.ResultCode;
import com.trademall.product.entity.Product;
import com.trademall.product.mapper.ProductMapper;
import com.trademall.stock.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final StockService stockService;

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
        List<CartItem> items = cartItemMapper.selectList(
                new QueryWrapper<CartItem>().eq("user_id", userId).orderByDesc("updated_at"));
        return items.stream().map(item -> {
            CartItemVO vo = new CartItemVO();
            vo.id = item.getId();
            vo.productId = item.getProductId();
            vo.quantity = item.getQuantity();
            vo.checked = item.getChecked();
            Product p = productMapper.selectById(item.getProductId());
            if (p != null) {
                vo.title = p.getTitle();
                vo.subtitle = p.getSubtitle();
                vo.image = p.getMainImage();
                vo.price = p.getPrice();
                vo.originalPrice = p.getOriginalPrice();
            }
            vo.availableStock = stockService.getAvailable(item.getProductId());
            vo.subtotal = (vo.price == null ? BigDecimal.ZERO : vo.price)
                    .multiply(BigDecimal.valueOf(item.getQuantity()));
            return vo;
        }).toList();
    }

    public void add(Long userId, Long productId, Integer quantity) {
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() != 1) {
            throw new BizException(ResultCode.BIZ_ERROR, "商品不存在或已下架");
        }
        // 唯一索引 (user_id, product_id) 兜底，重复加购改为数量累加
        CartItem existing = cartItemMapper.selectOne(new QueryWrapper<CartItem>()
                .eq("user_id", userId).eq("product_id", productId));
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + quantity);
            cartItemMapper.updateById(existing);
        } else {
            CartItem item = new CartItem();
            item.setUserId(userId);
            item.setProductId(productId);
            item.setQuantity(quantity);
            item.setChecked(1);
            cartItemMapper.insert(item);
        }
    }

    public void updateQuantity(Long userId, Long cartItemId, Integer quantity) {
        if (quantity == null || quantity < 1 || quantity > 99) {
            throw new BizException(ResultCode.PARAM_ERROR, "数量不合法");
        }
        CartItem item = checkOwner(userId, cartItemId);
        item.setQuantity(quantity);
        cartItemMapper.updateById(item);
    }

    public void updateChecked(Long userId, Long cartItemId, Integer checked) {
        CartItem item = checkOwner(userId, cartItemId);
        item.setChecked(checked == 1 ? 1 : 0);
        cartItemMapper.updateById(item);
    }

    public void remove(Long userId, Long cartItemId) {
        CartItem item = checkOwner(userId, cartItemId);
        cartItemMapper.deleteById(item.getId());
    }

    private CartItem checkOwner(Long userId, Long cartItemId) {
        CartItem item = cartItemMapper.selectById(cartItemId);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "购物车记录不存在");
        }
        return item;
    }
}
