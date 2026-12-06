package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.vo.KanbanVO;
import com.teamtask.service.KanbanService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/kanban")
@RequiredArgsConstructor
public class KanbanController {

    private final KanbanService kanbanService;

    @GetMapping
    public Result<KanbanVO> view(@RequestParam(defaultValue = "WEEK") String scope,
                                 @RequestParam(required = false) Long projectId,
                                 @RequestParam(required = false) Long assigneeId,
                                 @RequestParam(required = false)
                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(kanbanService.view(scope, projectId, assigneeId, date));
    }

    @GetMapping("/my")
    public Result<KanbanVO> my(@RequestParam(defaultValue = "WEEK") String scope,
                               @RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(kanbanService.my(scope, date));
    }
}
