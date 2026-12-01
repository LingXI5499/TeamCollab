package com.teamcollab.mapper.comment;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskCommentEntity;
import com.teamcollab.vo.TaskCommentVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 任务评论
public interface TaskCommentMapper extends BaseMapper<TaskCommentEntity> {

    List<TaskCommentVO> selectByTaskId(@Param("taskId") Long taskId);
}
