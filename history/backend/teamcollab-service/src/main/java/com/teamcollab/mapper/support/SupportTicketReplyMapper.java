package com.teamcollab.mapper.support;

import com.teamcollab.pojo.entity.SupportTicketReplyEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 工单回复数据访问。
// includeInternal=false 时过滤 is_internal=1：租户侧永远看不到客服内部备注。
public interface SupportTicketReplyMapper {

    int insert(SupportTicketReplyEntity reply);

    List<SupportTicketReplyEntity> selectByTicket(@Param("ticketId") Long ticketId,
                                                  @Param("includeInternal") boolean includeInternal);
}
