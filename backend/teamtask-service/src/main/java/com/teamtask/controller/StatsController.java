package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.vo.MemberStatsVO;
import com.teamtask.pojo.vo.OverviewVO;
import com.teamtask.pojo.vo.ProjectStatsVO;
import com.teamtask.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/overview")
    public Result<OverviewVO> overview() {
        return Result.ok(statsService.overview());
    }

    @GetMapping("/projects")
    public Result<List<ProjectStatsVO>> projects() {
        return Result.ok(statsService.projectStats());
    }

    @GetMapping("/members")
    public Result<List<MemberStatsVO>> members() {
        return Result.ok(statsService.memberStats());
    }
}
