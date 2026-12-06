package com.teamcollab.mapper.taskmodule;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskDelayApplyEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 任务延期申请
public interface TaskDelayApplyMapper extends BaseMapper<TaskDelayApplyEntity> {

    List<TaskDelayApplyEntity> selectByTaskId(@Param("taskId") Long taskId);

    // 已批准的延期次数，用于累计 ≤2 次校验
    Integer countApproved(@Param("taskId") Long taskId);
}
