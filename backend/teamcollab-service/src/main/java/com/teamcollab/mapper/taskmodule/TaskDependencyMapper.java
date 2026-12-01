package com.teamcollab.mapper.taskmodule;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskDependencyEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 任务依赖（甘特/关键路径）
public interface TaskDependencyMapper extends BaseMapper<TaskDependencyEntity> {

    List<TaskDependencyEntity> selectByProject(@Param("projectId") Long projectId);

    List<TaskDependencyEntity> selectByTaskId(@Param("taskId") Long taskId);
}
