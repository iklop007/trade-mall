package com.trademall.cart.domain;

import java.util.Collection;
import java.util.List;

/**
 * 购物车仓储接口
 */
public interface CartItemRepository {

    List<CartItem> listByUser(Long userId);

    CartItem findByUserAndProduct(Long userId, Long productId);

    CartItem findById(Long id);

    List<CartItem> findByIdsForCheckout(Long userId, Collection<Long> ids);

    void insert(CartItem item);

    void update(CartItem item);

    void deleteById(Long id);

    int deleteByIds(Long userId, Collection<Long> ids);
}
