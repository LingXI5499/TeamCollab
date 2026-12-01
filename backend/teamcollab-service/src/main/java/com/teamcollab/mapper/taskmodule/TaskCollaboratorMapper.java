package com.teamcollab.mapper.taskmodule;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskCollaboratorEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 任务协作者
public interface TaskCollaboratorMapper extends BaseMapper<TaskCollaboratorEntity> {

    List<Long> selectMemberIds(@Param("taskId") Long taskId);

    int deleteByTaskId(@Param("taskId") Long taskId);
}
