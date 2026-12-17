package com.trademall.cart.interfaces.rpc;

import com.trademall.api.cart.CartRpcService;
import com.trademall.api.cart.dto.CartItemDTO;
import com.trademall.cart.application.CartAppService;
import com.trademall.cart.domain.CartItem;
import com.trademall.common.BizException;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.Collection;
import java.util.List;

/**
 * 购物车 Dubbo 提供者（交易域下单前读取/校验、下单后清理）
 */
@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class CartRpcProvider implements CartRpcService {

    private final CartAppService cartAppService;

    @Override
    public List<CartItemDTO> listForCheckout(Long userId, Collection<Long> cartItemIds) throws BizException {
        return cartAppService.listForCheckout(userId, cartItemIds).stream()
                .map(this::toDTO).toList();
    }

    @Override
    public int removeByIds(Long userId, Collection<Long> cartItemIds) {
        return cartAppService.removeByIds(userId, cartItemIds);
    }

    private CartItemDTO toDTO(CartItem item) {
        CartItemDTO dto = new CartItemDTO();
        dto.setId(item.getId());
        dto.setUserId(item.getUserId());
        dto.setProductId(item.getProductId());
        dto.setQuantity(item.getQuantity());
        dto.setChecked(item.getChecked());
        return dto;
    }
}
