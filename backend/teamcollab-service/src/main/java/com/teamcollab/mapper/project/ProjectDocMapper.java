package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectDocEntity;
import org.apache.ibatis.annotations.Param;

// 项目文档（阶段复盘文档）
public interface ProjectDocMapper extends BaseMapper<ProjectDocEntity> {

    ProjectDocEntity selectByProjectAndTitle(@Param("projectId") Long projectId,
                                             @Param("title") String title);
}
