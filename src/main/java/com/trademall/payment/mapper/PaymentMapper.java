package com.trademall.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.trademall.payment.entity.Payment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface PaymentMapper extends BaseMapper<Payment> {

    /** 支付成功：1 -> 2（条件更新，重复回调不重复入账） */
    @Update("UPDATE t_payment SET status = 2, channel_trade_no = #{channelTradeNo}, pay_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = 1")
    int markSuccess(@Param("payNo") String payNo, @Param("channelTradeNo") String channelTradeNo);

    /** 退款：2 -> 4 */
    @Update("UPDATE t_payment SET status = 4, refund_time = NOW() " +
            "WHERE pay_no = #{payNo} AND status = 2")
    int markRefunded(@Param("payNo") String payNo);

    /** 支付失败：1 -> 3 */
    @Update("UPDATE t_payment SET status = 3 WHERE pay_no = #{payNo} AND status = 1")
    int markFail(@Param("payNo") String payNo);

    /** 失败后重试：3 -> 1 */
    @Update("UPDATE t_payment SET status = 1 WHERE pay_no = #{payNo} AND status = 3")
    int markWaitPay(@Param("payNo") String payNo);
}
