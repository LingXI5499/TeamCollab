package com.teamcollab.service.stats.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.plan.DailyPlanMapper;
import com.teamcollab.mapper.plan.PlanItemMapper;
import com.teamcollab.mapper.plan.WeekPlanMapper;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.stats.StatsMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.pojo.entity.DailyPlanEntity;
import com.teamcollab.service.stats.StatsService;
import com.teamcollab.vo.DailyPlanVO;
import com.teamcollab.vo.MemberLoadVO;
import com.teamcollab.vo.OverdueTaskVO;
import com.teamcollab.vo.PlanItemVO;
import com.teamcollab.vo.ProjectOverviewVO;
import com.teamcollab.vo.WeekPlanVO;
import com.teamcollab.vo.WorkbenchVO;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;

// 统计实现：工作台以当前成员为主体，项目报表先校验项目归属再聚合
@Service
public class StatsServiceImpl implements StatsService {

    private static final String LEVEL_WEEK = "WEEK";
    private static final String LEVEL_DAY = "DAY";

    // 待验收/逾期列表条数上限，工作台只看最近的
    private static final int WORKBENCH_LIMIT = 20;

    // 完成率趋势默认回看 30 天
    private static final int TREND_DAYS = 30;

    private final StatsMapper statsMapper;
    private final WeekPlanMapper weekPlanMapper;
    private final DailyPlanMapper dailyPlanMapper;
    private final PlanItemMapper planItemMapper;
    private final TaskMapper taskMapper;
    private final ProjectMapper projectMapper;

    public StatsServiceImpl(StatsMapper statsMapper,
                            WeekPlanMapper weekPlanMapper,
                            DailyPlanMapper dailyPlanMapper,
                            PlanItemMapper planItemMapper,
                            TaskMapper taskMapper,
                            ProjectMapper projectMapper) {
        this.statsMapper = statsMapper;
        this.weekPlanMapper = weekPlanMapper;
        this.dailyPlanMapper = dailyPlanMapper;
        this.planItemMapper = planItemMapper;
        this.taskMapper = taskMapper;
        this.projectMapper = projectMapper;
    }

    @Override
    public WorkbenchVO workbench() {
        Long memberId = UserContext.tenantMemberId();
        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        WorkbenchVO vo = new WorkbenchVO();
        vo.setWeekStart(monday);
        vo.setToday(today);
        // 本周本人周计划（跨项目），条目一并带出
        List<WeekPlanVO> weekPlans = weekPlanMapper.selectWeekPlans(null, memberId, monday);
        fillWeekItems(weekPlans);
        vo.setWeekPlans(weekPlans);
        // 今日日计划，没有则留空
        DailyPlanEntity todayEntity = dailyPlanMapper.selectByMemberAndDate(memberId, today);
        if (todayEntity != null) {
            DailyPlanVO todayPlan = dailyPlanMapper.selectDailyPlan(todayEntity.getId());
            if (todayPlan != null) {
                todayPlan.setItems(planItemMapper.selectByPlan(LEVEL_DAY, todayPlan.getId()));
            }
            vo.setTodayPlan(todayPlan);
        }
        // 待我验收 + 我的逾期任务
        vo.setPendingVerifications(taskMapper.selectVerifierTasks(memberId, null, WORKBENCH_LIMIT));
        vo.setOverdueTasks(taskMapper.selectOverdueTasks(memberId, null, today, WORKBENCH_LIMIT));
        // 本周任务总数与完成数按周计划条目口径统计
        int weekTaskTotal = 0;
        int weekTaskDone = 0;
        for (WeekPlanVO weekPlan : weekPlans) {
            if (weekPlan.getItems() == null) {
                continue;
            }
            for (PlanItemVO item : weekPlan.getItems()) {
                weekTaskTotal++;
                if ("DONE".equals(item.getTaskStatus())) {
                    weekTaskDone++;
                }
            }
        }
        vo.setWeekTaskTotal(weekTaskTotal);
        vo.setWeekTaskDone(weekTaskDone);
        return vo;
    }

    @Override
    public ProjectOverviewVO projectOverview(Long projectId) {
        requireProject(projectId);
        ProjectOverviewVO vo = statsMapper.selectProjectOverview(projectId);
        if (vo == null) {
            throw BusinessException.notFound("项目不存在");
        }
        // 完成进度按任务口径计算，阶段口径由前端自行展示
        int taskTotal = vo.getTaskTotal() == null ? 0 : vo.getTaskTotal();
        int taskDone = vo.getTaskDone() == null ? 0 : vo.getTaskDone();
        vo.setProgress(taskTotal == 0 ? 0 : (int) Math.round(taskDone * 100.0 / taskTotal));
        return vo;
    }

    @Override
    public List<MemberLoadVO> memberLoad(Long projectId, LocalDate weekStart) {
        requireProject(projectId);
        // 不传周起始则按本周统计
        LocalDate effectiveWeekStart = weekStart != null
                ? weekStart
                : LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return statsMapper.selectMemberLoads(projectId, effectiveWeekStart);
    }

    @Override
    public List<OverdueTaskVO> overdue(Long projectId) {
        requireProject(projectId);
        return statsMapper.selectOverdueByProject(projectId, LocalDate.now());
    }

    @Override
    public List<Map<String, Object>> completionTrend(Long projectId, LocalDate from, LocalDate to) {
        requireProject(projectId);
        // 默认回看最近 30 天
        LocalDate today = LocalDate.now();
        LocalDate effectiveFrom = from != null ? from : today.minusDays(TREND_DAYS - 1L);
        LocalDate effectiveTo = to != null ? to : today;
        return statsMapper.selectCompletionTrend(projectId, effectiveFrom, effectiveTo);
    }

    @Override
    public List<Map<String, Object>> delayDistribution(Long projectId) {
        requireProject(projectId);
        return statsMapper.selectDelayDistribution(projectId);
    }

    // 项目必须存在于当前租户，跨租户查不到即不存在
    private void requireProject(Long projectId) {
        if (projectId == null) {
            throw BusinessException.badRequest("项目不能为空");
        }
        if (projectMapper.selectProjectDetail(projectId) == null) {
            throw BusinessException.notFound("项目不存在");
        }
    }

    private void fillWeekItems(List<WeekPlanVO> plans) {
        if (plans == null) {
            return;
        }
        for (WeekPlanVO plan : plans) {
            plan.setItems(planItemMapper.selectByPlan(LEVEL_WEEK, plan.getId()));
        }
    }
}
