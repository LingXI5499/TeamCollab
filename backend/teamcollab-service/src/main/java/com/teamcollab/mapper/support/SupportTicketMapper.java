package com.teamcollab.mapper.support;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.SupportTicketEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 工单数据访问。SQL 见 resources/mapper/support/SupportTicketMapper.xml。
// 租户侧查询走自动租户隔离；客服看全部，用跨租户方法。
public interface SupportTicketMapper {

    int insert(SupportTicketEntity ticket);

    // 租户域按主键查（带租户隔离）
    SupportTicketEntity selectById(@Param("id") Long id);

    @InterceptorIgnore(tenantLine = "true")
    SupportTicketEntity selectByIdAcrossTenant(@Param("id") Long id);

    // 租户自己的工单
    List<SupportTicketEntity> selectPage(@Param("status") String status,
                                         @Param("category") String category,
                                         @Param("offset") int offset,
                                         @Param("size") int size);

    long countPage(@Param("status") String status,
                   @Param("category") String category);

    // 客服工单台：跨租户
    @InterceptorIgnore(tenantLine = "true")
    List<SupportTicketEntity> selectPlatformPage(@Param("tenantId") Long tenantId,
                                                 @Param("status") String status,
                                                 @Param("category") String category,
                                                 @Param("assigneeId") Long assigneeId,
                                                 @Param("offset") int offset,
                                                 @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countPlatformPage(@Param("tenantId") Long tenantId,
                           @Param("status") String status,
                           @Param("category") String category,
                           @Param("assigneeId") Long assigneeId);

    // 分派：首次分派同时把状态从 OPEN 推到 PROCESSING
    @InterceptorIgnore(tenantLine = "true")
    int assign(@Param("id") Long id, @Param("assigneeId") Long assigneeId);

    // 首次响应：SLA 计时结束点，只写一次
    @InterceptorIgnore(tenantLine = "true")
    int markFirstResponse(@Param("id") Long id, @Param("at") LocalDateTime at);

    @InterceptorIgnore(tenantLine = "true")
    int updateStatus(@Param("id") Long id,
                     @Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus);

    @InterceptorIgnore(tenantLine = "true")
    int resolve(@Param("id") Long id, @Param("at") LocalDateTime at);

    @InterceptorIgnore(tenantLine = "true")
    int close(@Param("id") Long id,
              @Param("csat") Integer csat,
              @Param("closedBy") Long closedBy,
              @Param("at") LocalDateTime at);

    // SLA 升级：超 4 小时未首次响应的工单
    @InterceptorIgnore(tenantLine = "true")
    List<SupportTicketEntity> selectNoResponseOverdue(@Param("deadline") LocalDateTime deadline,
                                                      @Param("limit") int limit);

    // 标记 SLA 逾期并记录升级对象（升级对象未知时传 null，看板上仍可见 OVERDUE）
    @InterceptorIgnore(tenantLine = "true")
    int markSlaOverdue(@Param("id") Long id, @Param("escalatedTo") Long escalatedTo);
}
