package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectTemplateRoleEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目模板预置角色
public interface ProjectTemplateRoleMapper extends BaseMapper<ProjectTemplateRoleEntity> {

    List<ProjectTemplateRoleEntity> selectByTemplateId(@Param("templateId") Long templateId);
}
