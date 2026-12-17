package com.trademall.api.cart;

import com.trademall.api.cart.dto.CartItemDTO;
import com.trademall.common.BizException;

import java.util.Collection;
import java.util.List;

/**
 * 购物车 RPC：交易域下单前读取/校验，下单成功后清理（事务外 best-effort）。
 */
public interface CartRpcService {

    /**
     * 结算读取：仅返回属于该用户的购物车项。
     * @throws BizException 购物车数据异常（存在不属于该用户的项）
     */
    List<CartItemDTO> listForCheckout(Long userId, Collection<Long> cartItemIds) throws BizException;

    /** 按用户删除购物车项（下单成功后清理），返回删除行数 */
    int removeByIds(Long userId, Collection<Long> cartItemIds);
}
