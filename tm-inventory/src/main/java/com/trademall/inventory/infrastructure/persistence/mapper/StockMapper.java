package com.trademall.inventory.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.inventory.domain.Stock;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 库存 Mapper —— 防超卖核心：所有变更均为"条件更新"，影响行数 = 0 即判定失败。
 */
public interface StockMapper extends BaseMapper<Stock> {

    /** 预扣：available -> locked（G1 stockReserve.try） */
    @Update("UPDATE t_stock SET available_stock = available_stock - #{qty}, " +
            "locked_stock = locked_stock + #{qty} " +
            "WHERE product_id = #{productId} AND available_stock >= #{qty}")
    int deductAvailable(@Param("productId") Long productId, @Param("qty") Integer qty);

    /** 确认扣减：locked 清零、total 减少（G2 stockConfirm.try） */
    @Update("UPDATE t_stock SET locked_stock = locked_stock - #{qty}, " +
            "total_stock = total_stock - #{qty} " +
            "WHERE product_id = #{productId} AND locked_stock >= #{qty}")
    int confirmLocked(@Param("productId") Long productId, @Param("qty") Integer qty);

    /** 确认回退：locked 与 total 恢复（G2 stockConfirm.cancel 逆迁移） */
    @Update("UPDATE t_stock SET locked_stock = locked_stock + #{qty}, " +
            "total_stock = total_stock + #{qty} " +
            "WHERE product_id = #{productId}")
    int restoreConfirmed(@Param("productId") Long productId, @Param("qty") Integer qty);

    /** 回补：locked -> available（关单释放 / G1 cancel） */
    @Update("UPDATE t_stock SET available_stock = available_stock + #{qty}, " +
            "locked_stock = locked_stock - #{qty} " +
            "WHERE product_id = #{productId} AND locked_stock >= #{qty}")
    int releaseLocked(@Param("productId") Long productId, @Param("qty") Integer qty);

    /** 退款回补：available 与 total 同时增加（G3 stockRestock.try，保证 available+locked=total 恒等） */
    @Update("UPDATE t_stock SET available_stock = available_stock + #{qty}, " +
            "total_stock = total_stock + #{qty} " +
            "WHERE product_id = #{productId}")
    int refundRelease(@Param("productId") Long productId, @Param("qty") Integer qty);

    /** 退款回补回退：available 与 total 同时减少（G3 stockRestock.cancel 逆迁移） */
    @Update("UPDATE t_stock SET available_stock = available_stock - #{qty}, " +
            "total_stock = total_stock - #{qty} " +
            "WHERE product_id = #{productId} AND available_stock >= #{qty}")
    int revertRestocked(@Param("productId") Long productId, @Param("qty") Integer qty);
}
