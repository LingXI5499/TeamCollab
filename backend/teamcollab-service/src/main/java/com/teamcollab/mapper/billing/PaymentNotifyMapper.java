package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.PaymentNotifyEntity;
import org.apache.ibatis.annotations.Param;

// 支付回调流水数据访问。SQL 见 resources/mapper/billing/PaymentNotifyMapper.xml。
// (channel, trade_no) 唯一键就是幂等键：插入冲突说明这笔回调已经收过。
public interface PaymentNotifyMapper {

    int insert(PaymentNotifyEntity notify);

    PaymentNotifyEntity selectByChannelTrade(@Param("channel") String channel,
                                             @Param("tradeNo") String tradeNo);

    // 处理失败时回写原因，保留流水供人工重放
    int markProcessed(@Param("id") Long id,
                      @Param("failReason") String failReason);
}
