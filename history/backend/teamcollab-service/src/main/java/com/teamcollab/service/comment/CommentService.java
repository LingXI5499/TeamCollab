package com.teamcollab.service.comment;

import com.teamcollab.dto.TaskCommentCreateDTO;
import com.teamcollab.vo.TaskCommentVO;

import java.util.List;

// 任务评论：列表与发表
public interface CommentService {

    // 评论列表，按时间正序
    List<TaskCommentVO> list(Long taskId);

    // 发表评论，作者为当前团队成员
    TaskCommentVO create(Long taskId, TaskCommentCreateDTO dto);
}
