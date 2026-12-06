package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.RefundNotifyEntity;
import org.apache.ibatis.annotations.Param;

// 退款回调流水数据访问。(channel, refund_trade_no) 唯一即幂等键。
public interface RefundNotifyMapper {

    int insert(RefundNotifyEntity notify);

    RefundNotifyEntity selectByChannelRefundTrade(@Param("channel") String channel,
                                                  @Param("refundTradeNo") String refundTradeNo);
}
