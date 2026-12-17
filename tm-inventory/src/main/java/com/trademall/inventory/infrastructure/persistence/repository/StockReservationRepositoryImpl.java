package com.trademall.inventory.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.trademall.inventory.domain.StockReservation;
import com.trademall.inventory.domain.StockReservationRepository;
import com.trademall.inventory.infrastructure.persistence.mapper.StockReservationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class StockReservationRepositoryImpl implements StockReservationRepository {

    private final StockReservationMapper reservationMapper;

    @Override
    public List<StockReservation> listByOrderNo(String orderNo) {
        return reservationMapper.selectList(new QueryWrapper<StockReservation>().eq("order_no", orderNo));
    }

    @Override
    public List<StockReservation> listExpiredReserved(int status, LocalDateTime before, int limit) {
        return reservationMapper.selectList(new QueryWrapper<StockReservation>()
                .eq("status", status)
                .le("created_at", before)
                .orderByAsc("id")
                .last("LIMIT " + limit));
    }

    @Override
    public void insert(StockReservation reservation) {
        reservationMapper.insert(reservation);
    }

    @Override
    public int casCancel(Long id) {
        return reservationMapper.casCancel(id);
    }

    @Override
    public int casConfirm(Long id) {
        return reservationMapper.casConfirm(id);
    }

    @Override
    public int casRevertToReserved(Long id) {
        return reservationMapper.casRevertToReserved(id);
    }

    @Override
    public int casRestock(Long id) {
        return reservationMapper.casRestock(id);
    }

    @Override
    public int casRevertToConfirmed(Long id) {
        return reservationMapper.casRevertToConfirmed(id);
    }

    @Override
    public int casRelease(Long id) {
        return reservationMapper.casRelease(id);
    }
}
