package com.teamcollab.controller.comment;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TaskCommentCreateDTO;
import com.teamcollab.service.comment.CommentService;
import com.teamcollab.vo.TaskCommentVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 任务评论接口，路径与 docs/api-design.md §4.3 对齐
@RestController
@RequestMapping("/api/tasks")
public class TaskCommentController {

    private final CommentService commentService;

    public TaskCommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    // 评论列表
    @RequirePerm("project:task:view")
    @GetMapping("/{id}/comments")
    public List<TaskCommentVO> list(@PathVariable("id") Long id) {
        return commentService.list(id);
    }

    // 发表评论，可 @ 提醒
    @RequirePerm("project:task:comment")
    @PostMapping("/{id}/comments")
    public TaskCommentVO create(@PathVariable("id") Long id,
                                @Valid @RequestBody TaskCommentCreateDTO dto) {
        return commentService.create(id, dto);
    }
}
