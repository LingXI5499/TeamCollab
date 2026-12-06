package com.teamcollab.mapper.taskmodule;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskConditionEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 任务完成条件
public interface TaskConditionMapper extends BaseMapper<TaskConditionEntity> {

    List<TaskConditionEntity> selectByTaskId(@Param("taskId") Long taskId);

    // 编辑任务时条件整体覆盖
    int deleteByTaskId(@Param("taskId") Long taskId);
}
