package com.trademall.trade.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.trade.domain.order.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 订单 Mapper —— 状态流转一律"条件更新"：WHERE status = 旧状态 且 version = 旧版本，
 * 影响行数 = 0 说明并发冲突或状态已被其他流程变更，调用方据此处理。
 */
public interface OrderMapper extends BaseMapper<Order> {

    /** 支付成功：10 -> 20 */
    @Update("UPDATE t_order SET status = 20, pay_time = NOW(), version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 10 AND version = #{version}")
    int markPaid(@Param("orderNo") String orderNo, @Param("version") Integer version);

    /** 发货：20 -> 30 */
    @Update("UPDATE t_order SET status = 30, ship_time = NOW(), version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 20 AND version = #{version}")
    int markShipped(@Param("orderNo") String orderNo, @Param("version") Integer version);

    /** 签收：30 -> 40 */
    @Update("UPDATE t_order SET status = 40, sign_time = NOW(), version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 30 AND version = #{version}")
    int markSigned(@Param("orderNo") String orderNo, @Param("version") Integer version);

    /** 完成：40 -> 50 */
    @Update("UPDATE t_order SET status = 50, complete_time = NOW(), version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 40 AND version = #{version}")
    int markCompleted(@Param("orderNo") String orderNo, @Param("version") Integer version);

    /** 关闭：10 -> 60（超时未支付 / 用户取消） */
    @Update("UPDATE t_order SET status = 60, close_time = NOW(), close_reason = #{reason}, version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 10 AND version = #{version}")
    int markClosed(@Param("orderNo") String orderNo, @Param("version") Integer version, @Param("reason") String reason);

    /** 申请售后：20/30/40 -> 70 */
    @Update("UPDATE t_order SET status = 70, version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = #{fromStatus} AND version = #{version}")
    int markRefunding(@Param("orderNo") String orderNo, @Param("fromStatus") Integer fromStatus,
                      @Param("version") Integer version);

    /** 退款成功：70 -> 80 */
    @Update("UPDATE t_order SET status = 80, close_time = NOW(), version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 70 AND version = #{version}")
    int markRefunded(@Param("orderNo") String orderNo, @Param("version") Integer version);

    /** 售后拒绝/关闭：70 -> 20（回退到已支付，可重新申请） */
    @Update("UPDATE t_order SET status = 20, version = version + 1 " +
            "WHERE order_no = #{orderNo} AND status = 70 AND version = #{version}")
    int markPaidFromRefund(@Param("orderNo") String orderNo, @Param("version") Integer version);

    /** 今日订单数（运营总览） */
    @Select("SELECT COUNT(*) FROM t_order WHERE created_at >= CURDATE()")
    long countTodayOrders();

    /** 待支付订单数（运营总览） */
    @Select("SELECT COUNT(*) FROM t_order WHERE status = 10")
    long countWaitPayOrders();
}
