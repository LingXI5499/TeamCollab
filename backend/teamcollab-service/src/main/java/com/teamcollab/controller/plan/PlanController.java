package com.teamcollab.controller.plan;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.DailyPlanGenerateDTO;
import com.teamcollab.dto.DailyPlanSubmitDTO;
import com.teamcollab.dto.PlanItemAddDTO;
import com.teamcollab.dto.WeekPlanCreateDTO;
import com.teamcollab.service.plan.PlanService;
import com.teamcollab.vo.DailyPlanVO;
import com.teamcollab.vo.PlanItemVO;
import com.teamcollab.vo.WeekPlanVO;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

// 计划接口，路径与 docs/api-design.md §4.4 对齐
@RestController
@RequestMapping("/api/plans")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    // 新建本人周计划
    @RequirePerm("project:plan:manage")
    @PostMapping("/weeks")
    public WeekPlanVO createWeek(@Valid @RequestBody WeekPlanCreateDTO dto) {
        return planService.createWeek(dto);
    }

    // 项目/成员维度的计划列表
    @RequirePerm("project:plan:view")
    @GetMapping
    public Map<String, Object> listPlans(
            @RequestParam(value = "projectId", required = false) Long projectId,
            @RequestParam(value = "memberId", required = false) Long memberId,
            @RequestParam(value = "weekStart", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestParam(value = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return planService.listPlans(projectId, memberId, weekStart, from, to);
    }

    // 周计划详情，含条目
    @RequirePerm("project:plan:view")
    @GetMapping("/weeks/{id}")
    public WeekPlanVO getWeek(@PathVariable("id") Long id) {
        return planService.getWeek(id);
    }

    // 任务排入本周
    @RequirePerm("project:plan:manage")
    @PostMapping("/weeks/{id}/tasks")
    public PlanItemVO addTaskToWeek(@PathVariable("id") Long id,
                                    @Valid @RequestBody PlanItemAddDTO dto) {
        return planService.addTaskToWeek(id, dto);
    }

    // 移出本周
    @RequirePerm("project:plan:manage")
    @DeleteMapping("/weeks/{id}/tasks/{taskId}")
    public void removeTaskFromWeek(@PathVariable("id") Long id,
                                   @PathVariable("taskId") Long taskId) {
        planService.removeTaskFromWeek(id, taskId);
    }

    // 发布周计划
    @RequirePerm("project:plan:manage")
    @PostMapping("/weeks/{id}/publish")
    public void publishWeek(@PathVariable("id") Long id) {
        planService.publishWeek(id);
    }

    // 从周计划生成本人日计划
    @RequirePerm("project:plan:manage")
    @PostMapping("/daily/generate")
    public DailyPlanVO generateDaily(@Valid @RequestBody DailyPlanGenerateDTO dto) {
        return planService.generateDaily(dto);
    }

    // 任务排入某日
    @RequirePerm("project:plan:manage")
    @PostMapping("/daily/{id}/tasks")
    public PlanItemVO addTaskToDay(@PathVariable("id") Long id,
                                   @Valid @RequestBody PlanItemAddDTO dto) {
        return planService.addTaskToDay(id, dto);
    }

    // 提交日报，当天锁定；report/actualHours 可选
    @RequirePerm("project:plan:manage")
    @PostMapping("/daily/{id}/submit")
    public DailyPlanVO submitDaily(@PathVariable("id") Long id,
                                   @Valid @RequestBody(required = false) DailyPlanSubmitDTO dto) {
        return planService.submitDaily(id, dto);
    }

    // 项目负责人解锁日报
    @RequirePerm("project:phase:accept")
    @PostMapping("/daily/{id}/unlock")
    public DailyPlanVO unlockDaily(@PathVariable("id") Long id) {
        return planService.unlockDaily(id);
    }
}
