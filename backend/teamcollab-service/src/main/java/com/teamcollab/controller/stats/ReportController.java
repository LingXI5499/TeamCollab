package com.teamcollab.controller.stats;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.service.stats.StatsService;
import com.teamcollab.vo.MemberLoadVO;
import com.teamcollab.vo.OverdueTaskVO;
import com.teamcollab.vo.ProjectOverviewVO;
import com.teamcollab.vo.WorkbenchVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// 统计与工作台接口，路径与 docs/api-design.md §9 对齐
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final StatsService statsService;

    public ReportController(StatsService statsService) {
        this.statsService = statsService;
    }

    // 我的工作台：登录即可，无需项目权限
    @GetMapping("/workbench")
    public WorkbenchVO workbench() {
        return statsService.workbench();
    }

    // 项目概览（进度 / 阶段）
    @RequirePerm("project:view")
    @GetMapping("/projects/{id}/overview")
    public ProjectOverviewVO projectOverview(@PathVariable("id") Long id) {
        return statsService.projectOverview(id);
    }

    // 成员负载（周计划统计）
    @RequirePerm("project:member:view")
    @GetMapping("/projects/{id}/members")
    public List<MemberLoadVO> memberLoad(@PathVariable("id") Long id,
                                         @RequestParam(value = "weekStart", required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return statsService.memberLoad(id, weekStart);
    }

    // 逾期任务清单
    @RequirePerm("project:task:view")
    @GetMapping("/overdue")
    public List<OverdueTaskVO> overdue(
            @RequestParam(value = "projectId", required = false) Long projectId) {
        return statsService.overdue(projectId);
    }

    // 完成率趋势，默认回看最近 30 天
    @RequirePerm("project:view")
    @GetMapping("/projects/{id}/completion-trend")
    public List<Map<String, Object>> completionTrend(
            @PathVariable("id") Long id,
            @RequestParam(value = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statsService.completionTrend(id, from, to);
    }

    // 延期分布：按延期次数分桶
    @RequirePerm("project:view")
    @GetMapping("/projects/{id}/delay-distribution")
    public List<Map<String, Object>> delayDistribution(@PathVariable("id") Long id) {
        return statsService.delayDistribution(id);
    }
}
