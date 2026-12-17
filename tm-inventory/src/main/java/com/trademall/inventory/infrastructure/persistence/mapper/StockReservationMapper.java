package com.trademall.inventory.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.inventory.domain.StockReservation;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 库存预占台账 Mapper：全部状态迁移为条件更新（id + 旧状态），影响行数裁决幂等。
 */
public interface StockReservationMapper extends BaseMapper<StockReservation> {

    /** RESERVED → CANCELLED（G1 stockReserve.cancel） */
    @Update("UPDATE t_stock_reservation SET status=4, updated_at=NOW(3) WHERE id=#{id} AND status=1")
    int casCancel(@Param("id") Long id);

    /** RESERVED → CONFIRMED（G2 stockConfirm.try） */
    @Update("UPDATE t_stock_reservation SET status=2, updated_at=NOW(3) WHERE id=#{id} AND status=1")
    int casConfirm(@Param("id") Long id);

    /** CONFIRMED → RESERVED（G2 stockConfirm.cancel 逆迁移） */
    @Update("UPDATE t_stock_reservation SET status=1, updated_at=NOW(3) WHERE id=#{id} AND status=2")
    int casRevertToReserved(@Param("id") Long id);

    /** CONFIRMED → RESTOCKED（G3 stockRestock.try） */
    @Update("UPDATE t_stock_reservation SET status=5, updated_at=NOW(3) WHERE id=#{id} AND status=2")
    int casRestock(@Param("id") Long id);

    /** RESTOCKED → CONFIRMED（G3 stockRestock.cancel 逆迁移） */
    @Update("UPDATE t_stock_reservation SET status=2, updated_at=NOW(3) WHERE id=#{id} AND status=5")
    int casRevertToConfirmed(@Param("id") Long id);

    /** RESERVED → RELEASED（ORDER_CLOSED 关单释放） */
    @Update("UPDATE t_stock_reservation SET status=3, updated_at=NOW(3) WHERE id=#{id} AND status=1")
    int casRelease(@Param("id") Long id);
}
