package com.teamcollab.mapper.tenant;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TenantInviteEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

// 邀请数据访问
public interface TenantInviteMapper extends BaseMapper<TenantInviteEntity> {

    // 邀请预览和接受发生在登录前，没有租户上下文，必须绕开自动租户过滤
    @InterceptorIgnore(tenantLine = "true")
    TenantInviteEntity selectByCode(@Param("code") String code);

    @InterceptorIgnore(tenantLine = "true")
    int markAccepted(@Param("id") Long id,
                     @Param("acceptMemberId") Long acceptMemberId,
                     @Param("acceptedUserId") Long acceptedUserId,
                     @Param("acceptedTime") LocalDateTime acceptedTime);

    @InterceptorIgnore(tenantLine = "true")
    int markExpired(@Param("id") Long id);
}
