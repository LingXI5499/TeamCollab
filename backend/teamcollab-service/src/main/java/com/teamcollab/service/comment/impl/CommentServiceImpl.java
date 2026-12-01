package com.teamcollab.service.comment.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.TaskCommentCreateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.comment.TaskCommentMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.pojo.entity.TaskCommentEntity;
import com.teamcollab.service.comment.CommentService;
import com.teamcollab.vo.TaskCommentVO;
import com.teamcollab.vo.TaskDetailVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// 任务评论实现：任务必须存在，租户隔离由拦截器兜底
@Service
public class CommentServiceImpl implements CommentService {

    private final TaskCommentMapper taskCommentMapper;
    private final TaskMapper taskMapper;

    public CommentServiceImpl(TaskCommentMapper taskCommentMapper, TaskMapper taskMapper) {
        this.taskCommentMapper = taskCommentMapper;
        this.taskMapper = taskMapper;
    }

    @Override
    public List<TaskCommentVO> list(Long taskId) {
        requireTask(taskId);
        return taskCommentMapper.selectByTaskId(taskId);
    }

    @Override
    @Transactional
    public TaskCommentVO create(Long taskId, TaskCommentCreateDTO dto) {
        requireTask(taskId);
        Long memberId = UserContext.tenantMemberId();
        TaskCommentEntity comment = new TaskCommentEntity();
        comment.setTaskId(taskId);
        comment.setMemberId(memberId);
        comment.setContent(dto.getContent());
        // 不传类型按纯文本处理，与库内默认值一致
        comment.setContentType(dto.getContentType() == null || dto.getContentType().isBlank()
                ? "TEXT" : dto.getContentType());
        comment.setCreateTime(LocalDateTime.now());
        taskCommentMapper.insert(comment);
        // 自增主键回填后组装出参
        TaskCommentVO vo = new TaskCommentVO();
        vo.setId(comment.getId());
        vo.setTaskId(comment.getTaskId());
        vo.setMemberId(comment.getMemberId());
        vo.setMemberName(UserContext.require().getUserName());
        vo.setContent(comment.getContent());
        vo.setContentType(comment.getContentType());
        vo.setCreateTime(comment.getCreateTime());
        return vo;
    }

    // 任务必须存在，跨租户查不到即不存在
    private TaskDetailVO requireTask(Long taskId) {
        TaskDetailVO task = taskMapper.selectTaskDetail(taskId);
        if (task == null) {
            throw BusinessException.notFound("任务不存在");
        }
        return task;
    }
}
