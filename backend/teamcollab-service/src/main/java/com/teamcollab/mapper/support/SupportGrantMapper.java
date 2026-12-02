package com.teamcollab.mapper.support;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.SupportGrantEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 只读授权数据访问。SQL 见 resources/mapper/support/SupportGrantMapper.xml。
// 授权窗口的最终兜底是数据库 CHECK（chk_grant_24h），这里只负责存取。
public interface SupportGrantMapper {

    int insert(SupportGrantEntity grant);

    SupportGrantEntity selectById(@Param("id") Long id);

    @InterceptorIgnore(tenantLine = "true")
    SupportGrantEntity selectByIdAcrossTenant(@Param("id") Long id);

    // 某工单下的授权记录（客服视角，跨租户）
    @InterceptorIgnore(tenantLine = "true")
    List<SupportGrantEntity> selectByTicketAcrossTenant(@Param("ticketId") Long ticketId);

    // 租户自己的授权台账（本租户）
    List<SupportGrantEntity> selectByTenant(@Param("offset") int offset, @Param("size") int size);

    long countByTenant();

    // 批准：REQUESTED → APPROVED + ACTIVE
    int approve(@Param("id") Long id, @Param("approvedBy") Long approvedBy);

    // 驳回
    int reject(@Param("id") Long id, @Param("approvedBy") Long approvedBy,
               @Param("reason") String reason);

    // 撤销
    int revoke(@Param("id") Long id, @Param("at") LocalDateTime at);

    // 到期失效（定时任务兜底）
    int expire(@Param("id") Long id);

    // 扫出已过期但仍标 ACTIVE 的授权
    @InterceptorIgnore(tenantLine = "true")
    List<SupportGrantEntity> selectExpiredActive(@Param("now") LocalDateTime now,
                                                 @Param("limit") int limit);

    // 当前有效的授权数，客服申请时提示"已有生效中的授权"
    @InterceptorIgnore(tenantLine = "true")
    int countActive(@Param("granteeId") Long granteeId, @Param("tenantId") Long tenantId,
                    @Param("now") LocalDateTime now);
}
