package com.trademall.payment.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.payment.domain.payment.Payment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface PaymentMapper extends BaseMapper<Payment> {

    /** 支付成功：1 -> 2（条件更新，重复回调不重复入账） */
    @Update("UPDATE t_payment SET status = 2, channel_trade_no = #{channelTradeNo}, pay_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = 1")
    int markSuccess(@Param("payNo") String payNo, @Param("channelTradeNo") String channelTradeNo);

    /** 退款（G3 TCC try）：2 -> 4 并记录退款单号（cancel 回退依据） */
    @Update("UPDATE t_payment SET status = 4, refund_no = #{refundNo}, refund_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = 2")
    int markRefundedWithRefundNo(@Param("payNo") String payNo, @Param("refundNo") String refundNo);

    /** 退款回退（G3 TCC cancel）：4 -> 2 逆迁移 */
    @Update("UPDATE t_payment SET status = 2, refund_no = NULL, refund_time = NULL " +
            "WHERE pay_no = #{payNo} AND refund_no = #{refundNo} AND status = 4")
    int revertRefunded(@Param("payNo") String payNo, @Param("refundNo") String refundNo);

    /** G2b 自动退款：1 -> 2 -> 4 一步完成（本地 AT 事务内） */
    @Update("UPDATE t_payment SET status = 4, channel_trade_no = #{channelTradeNo}, pay_time = NOW(), " +
            "refund_no = #{refundNo}, refund_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = 1")
    int markSuccessAndRefunded(@Param("payNo") String payNo, @Param("channelTradeNo") String channelTradeNo,
                               @Param("refundNo") String refundNo);

    /** 支付失败：1 -> 3 */
    @Update("UPDATE t_payment SET status = 3 WHERE pay_no = #{payNo} AND status = 1")
    int markFail(@Param("payNo") String payNo);

    /** 失败后重试：3 -> 1 */
    @Update("UPDATE t_payment SET status = 1 WHERE pay_no = #{payNo} AND status = 3")
    int markWaitPay(@Param("payNo") String payNo);

    /** 今日支付金额（运营总览，成功+已退款） */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM t_payment WHERE status IN (2, 4) AND pay_time >= CURDATE()")
    java.math.BigDecimal sumTodayPayAmount();
}
