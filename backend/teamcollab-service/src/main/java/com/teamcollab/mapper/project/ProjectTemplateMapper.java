package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectTemplateEntity;

import java.util.List;

// 项目模板数据访问（平台级表，不参与租户隔离）
public interface ProjectTemplateMapper extends BaseMapper<ProjectTemplateEntity> {

    List<ProjectTemplateEntity> selectAvailable();
}
