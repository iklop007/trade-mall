package com.trademall.inventory.domain;

import java.util.List;

public interface StockReservationRepository {

    List<StockReservation> listByOrderNo(String orderNo);

    List<StockReservation> listExpiredReserved(int status, java.time.LocalDateTime before, int limit);

    void insert(StockReservation reservation);

    /** RESERVED → CANCELLED（G1 cancel） */
    int casCancel(Long id);

    /** RESERVED → CONFIRMED（G2 try） */
    int casConfirm(Long id);

    /** CONFIRMED → RESERVED（G2 cancel 逆迁移） */
    int casRevertToReserved(Long id);

    /** CONFIRMED → RESTOCKED（G3 try） */
    int casRestock(Long id);

    /** RESTOCKED → CONFIRMED（G3 cancel 逆迁移） */
    int casRevertToConfirmed(Long id);

    /** RESERVED → RELEASED（ORDER_CLOSED 关单释放） */
    int casRelease(Long id);
}
