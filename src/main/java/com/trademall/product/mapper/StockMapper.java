package com.trademall.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.product.entity.Stock;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 库存 Mapper。
 * 防超卖核心：所有扣减/回补 SQL 均为"条件更新"，
 * 以 WHERE 条件（available >= qty / locked >= qty）保证并发下不超卖，
 * 影响行数 = 0 即判定失败。
 */
public interface StockMapper extends BaseMapper<Stock> {

    /**
     * 预扣：available -> locked（下单时调用）
     */
    @Update("UPDATE t_stock SET available_stock = available_stock - #{qty}, " +
            "locked_stock = locked_stock + #{qty} " +
            "WHERE product_id = #{productId} AND available_stock >= #{qty}")
    int deductAvailable(@Param("productId") Long productId, @Param("qty") Integer qty);

    /**
     * 确认扣减：支付成功后 locked 清零、total 减少
     */
    @Update("UPDATE t_stock SET locked_stock = locked_stock - #{qty}, " +
            "total_stock = total_stock - #{qty} " +
            "WHERE product_id = #{productId} AND locked_stock >= #{qty}")
    int confirmLocked(@Param("productId") Long productId, @Param("qty") Integer qty);

    /**
     * 回补：locked -> available（关单/未发货退款时调用）
     */
    @Update("UPDATE t_stock SET available_stock = available_stock + #{qty}, " +
            "locked_stock = locked_stock - #{qty} " +
            "WHERE product_id = #{productId} AND locked_stock >= #{qty}")
    int releaseLocked(@Param("productId") Long productId, @Param("qty") Integer qty);

    /**
     * 退款回补：已确认扣减的商品退回，available 与 total 同时增加（保证 available + locked = total 恒等）
     */
    @Update("UPDATE t_stock SET available_stock = available_stock + #{qty}, " +
            "total_stock = total_stock + #{qty} " +
            "WHERE product_id = #{productId}")
    int refundRelease(@Param("productId") Long productId, @Param("qty") Integer qty);
}
