package com.trademall.cart.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.cart.domain.CartItem;
import com.trademall.cart.domain.CartItemRepository;
import com.trademall.cart.infrastructure.persistence.mapper.CartItemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class CartItemRepositoryImpl implements CartItemRepository {

    private final CartItemMapper cartItemMapper;

    @Override
    public List<CartItem> listByUser(Long userId) {
        return cartItemMapper.selectList(new QueryWrapper<CartItem>()
                .eq("user_id", userId).orderByDesc("updated_at"));
    }

    @Override
    public CartItem findByUserAndProduct(Long userId, Long productId) {
        return cartItemMapper.selectOne(new QueryWrapper<CartItem>()
                .eq("user_id", userId).eq("product_id", productId));
    }

    @Override
    public CartItem findById(Long id) {
        return cartItemMapper.selectById(id);
    }

    @Override
    public List<CartItem> findByIdsForCheckout(Long userId, Collection<Long> ids) {
        return cartItemMapper.selectList(new QueryWrapper<CartItem>()
                .eq("user_id", userId).in("id", ids));
    }

    @Override
    public void insert(CartItem item) {
        cartItemMapper.insert(item);
    }

    @Override
    public void update(CartItem item) {
        cartItemMapper.updateById(item);
    }

    @Override
    public void deleteById(Long id) {
        cartItemMapper.deleteById(id);
    }

    @Override
    public int deleteByIds(Long userId, Collection<Long> ids) {
        return cartItemMapper.delete(new QueryWrapper<CartItem>()
                .eq("user_id", userId).in("id", ids));
    }
}
