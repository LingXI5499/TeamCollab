package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectMemberRoleEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

// 成员项目角色数据访问
public interface ProjectMemberRoleMapper extends BaseMapper<ProjectMemberRoleEntity> {

    List<String> selectRoleCodes(@Param("projectId") Long projectId,
                                 @Param("memberId") Long memberId);

    // 一次查出项目内全部成员角色，Service 按 memberId 聚合
    List<Map<String, Object>> selectMemberRoles(@Param("projectId") Long projectId);

    // 重新授权前先清空该成员在当前项目的角色
    List<ProjectMemberRoleEntity> selectByProjectAndMember(@Param("projectId") Long projectId,
                                                           @Param("memberId") Long memberId);

    int deleteByProjectAndMember(@Param("projectId") Long projectId,
                                 @Param("memberId") Long memberId);
}
