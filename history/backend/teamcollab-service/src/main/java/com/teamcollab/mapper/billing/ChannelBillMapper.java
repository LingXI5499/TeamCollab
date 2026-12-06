package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.ChannelBillEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 渠道账单数据访问。
// uk_channel_trade_type(channel, trade_no, bill_type) 保证重复导入不产生重复行。
public interface ChannelBillMapper {

    // 批量导入：用 INSERT IGNORE，重复行直接跳过，导入幂等
    int batchInsert(@Param("bills") List<ChannelBillEntity> bills);

    ChannelBillEntity selectByTrade(@Param("channel") String channel,
                                    @Param("tradeNo") String tradeNo,
                                    @Param("billType") String billType);

    // 某渠道在给定时间窗内的账单，对账时与订单逐笔比对
    List<ChannelBillEntity> selectByChannelAndTime(@Param("channel") String channel,
                                                   @Param("from") java.time.LocalDateTime from,
                                                   @Param("to") java.time.LocalDateTime to);
}
