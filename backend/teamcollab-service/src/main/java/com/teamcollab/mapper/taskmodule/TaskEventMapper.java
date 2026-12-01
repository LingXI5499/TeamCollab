package com.teamcollab.mapper.taskmodule;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskEventEntity;
import com.teamcollab.vo.TaskEventVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 任务事件流（只追加）
public interface TaskEventMapper extends BaseMapper<TaskEventEntity> {

    List<TaskEventVO> selectByTaskId(@Param("taskId") Long taskId);
}
