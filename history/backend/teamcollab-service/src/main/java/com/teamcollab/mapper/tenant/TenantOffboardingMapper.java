package com.teamcollab.mapper.tenant;

import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.pojo.entity.TenantOffboardingEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 租户注销与数据交付的数据访问：注销单与 OWNER 校验
@Mapper
public interface TenantOffboardingMapper {

    // 查指定用户在指定租户下的成员关系，用于校验 OWNER 身份
    TenantMemberEntity selectMemberByUser(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    // 某租户的全部注销单，按创建时间倒序
    List<TenantOffboardingEntity> selectByTenant(@Param("tenantId") Long tenantId);

    // 某租户当前进行中的注销单（APPLIED/APPROVED/PACKING/READY）
    TenantOffboardingEntity selectActiveByTenant(@Param("tenantId") Long tenantId);

    TenantOffboardingEntity selectByIdAndTenant(@Param("id") Long id, @Param("tenantId") Long tenantId);

    int insertOffboarding(TenantOffboardingEntity entity);

    int updateOffboarding(TenantOffboardingEntity entity);
}
