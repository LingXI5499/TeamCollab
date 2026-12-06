package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.vo.PlatformStatsVO;
import com.teamtask.service.PlatformStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform/stats")
@RequiredArgsConstructor
public class PlatformStatsController {

    private final PlatformStatsService statsService;

    @GetMapping
    public Result<PlatformStatsVO> stats() {
        return Result.ok(statsService.stats());
    }
}
