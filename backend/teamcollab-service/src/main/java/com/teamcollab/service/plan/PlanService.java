package com.teamcollab.service.plan;

import com.teamcollab.dto.DailyPlanGenerateDTO;
import com.teamcollab.dto.DailyPlanSubmitDTO;
import com.teamcollab.dto.PlanItemAddDTO;
import com.teamcollab.dto.WeekPlanCreateDTO;
import com.teamcollab.vo.DailyPlanVO;
import com.teamcollab.vo.PlanItemVO;
import com.teamcollab.vo.WeekPlanVO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// 计划：周计划（主线）、日计划生成与提交解锁、计划条目排入移出
public interface PlanService {

    // 新建本人周计划，成员 × 项目 × 周一唯一
    WeekPlanVO createWeek(WeekPlanCreateDTO dto);

    // 周计划列表（项目/成员/周维度过滤）
    List<WeekPlanVO> listWeeks(Long projectId, Long memberId, LocalDate weekStart);

    // 周计划详情，含计划条目
    WeekPlanVO getWeek(Long weekId);

    // 任务排入本周，写 plan_item(plan_level='WEEK')
    PlanItemVO addTaskToWeek(Long weekId, PlanItemAddDTO dto);

    // 任务移出本周
    void removeTaskFromWeek(Long weekId, Long taskId);

    // 发布周计划
    void publishWeek(Long weekId);

    // 从本人周计划生成本人日计划，并把周条目复制为日条目
    DailyPlanVO generateDaily(DailyPlanGenerateDTO dto);

    // 任务排入某日，写 plan_item(plan_level='DAY')，已锁定不可排
    PlanItemVO addTaskToDay(Long dailyId, PlanItemAddDTO dto);

    // 提交日报，当天锁定，带乐观锁
    DailyPlanVO submitDaily(Long dailyId, DailyPlanSubmitDTO dto);

    // 项目负责人解锁日报
    DailyPlanVO unlockDaily(Long dailyId);

    // 日计划列表（成员 + 日期区间）
    List<DailyPlanVO> listDaily(Long memberId, LocalDate from, LocalDate to);

    // 项目/成员维度的计划列表，返回 weeks + dailies
    Map<String, Object> listPlans(Long projectId, Long memberId, LocalDate weekStart,
                                  LocalDate from, LocalDate to);
}
