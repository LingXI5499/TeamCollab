package com.teamcollab.mapper.rbac;

import com.teamcollab.pojo.entity.OperationLogEntity;
import org.apache.ibatis.annotations.Mapper;

// 平台 RBAC 变更的审计落库：只追加，不更新与删除
@Mapper
public interface OperationLogMapper {

    int insertLog(OperationLogEntity entity);
}
