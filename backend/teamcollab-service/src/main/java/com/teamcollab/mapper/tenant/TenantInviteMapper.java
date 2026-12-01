package com.teamcollab.mapper.tenant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TenantInviteEntity;
import org.apache.ibatis.annotations.Param;

// 邀请数据访问
public interface TenantInviteMapper extends BaseMapper<TenantInviteEntity> {

    TenantInviteEntity selectByCode(@Param("code") String code);
}
