package com.teamcollab.service.plan.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.DailyPlanGenerateDTO;
import com.teamcollab.dto.DailyPlanSubmitDTO;
import com.teamcollab.dto.PlanItemAddDTO;
import com.teamcollab.dto.WeekPlanCreateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.plan.DailyPlanMapper;
import com.teamcollab.mapper.plan.PlanItemMapper;
import com.teamcollab.mapper.plan.WeekPlanMapper;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.pojo.entity.DailyPlanEntity;
import com.teamcollab.pojo.entity.PlanItemEntity;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.TaskEntity;
import com.teamcollab.pojo.entity.WeekPlanEntity;
import com.teamcollab.service.plan.PlanService;
import com.teamcollab.vo.DailyPlanVO;
import com.teamcollab.vo.PlanItemVO;
import com.teamcollab.vo.WeekPlanVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 计划实现：周计划是主线，日计划挂在周下；条目唯一靠 (plan_level, plan_id, task_id)
@Service
public class PlanServiceImpl implements PlanService {

    private static final String LEVEL_WEEK = "WEEK";
    private static final String LEVEL_DAY = "DAY";

    private final WeekPlanMapper weekPlanMapper;
    private final DailyPlanMapper dailyPlanMapper;
    private final PlanItemMapper planItemMapper;
    private final TaskMapper taskMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;

    public PlanServiceImpl(WeekPlanMapper weekPlanMapper,
                           DailyPlanMapper dailyPlanMapper,
                           PlanItemMapper planItemMapper,
                           TaskMapper taskMapper,
                           ProjectMapper projectMapper,
                           ProjectMemberMapper projectMemberMapper) {
        this.weekPlanMapper = weekPlanMapper;
        this.dailyPlanMapper = dailyPlanMapper;
        this.planItemMapper = planItemMapper;
        this.taskMapper = taskMapper;
        this.projectMapper = projectMapper;
        this.projectMemberMapper = projectMemberMapper;
    }

    @Override
    @Transactional
    public WeekPlanVO createWeek(WeekPlanCreateDTO dto) {
        Long memberId = UserContext.tenantMemberId();
        // 项目必须存在于当前租户（租户隔离由拦截器兜底）
        if (projectMapper.selectProjectDetail(dto.getProjectId()) == null) {
            throw BusinessException.notFound("项目不存在");
        }
        // 周计划归本人，DTO 带了成员也只允许是本人
        if (dto.getMemberId() != null && !dto.getMemberId().equals(memberId)) {
            throw BusinessException.forbidden("周计划成员必须是本人");
        }
        // 周起始：DTO 必传，兜底取本周周一
        LocalDate weekStart = dto.getWeekStart() != null
                ? dto.getWeekStart()
                : LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        // 成员 × 项目 × 周一唯一，重复创建直接冲突
        if (weekPlanMapper.selectByUnique(memberId, dto.getProjectId(), weekStart) != null) {
            throw BusinessException.conflict("该周计划已存在");
        }
        // 承接人必须在项目中且在册
        ProjectMemberEntity projectMember = projectMemberMapper.selectMember(dto.getProjectId(), memberId);
        if (projectMember == null || !"ACTIVE".equals(projectMember.getJoinStatus())) {
            throw BusinessException.badRequest("该成员不在项目中");
        }
        WeekPlanEntity week = new WeekPlanEntity();
        week.setProjectId(dto.getProjectId());
        week.setPhaseId(dto.getPhaseId());
        week.setMemberId(memberId);
        week.setWeekStart(weekStart);
        week.setContent(dto.getContent());
        week.setPlannedHours(dto.getPlannedHours());
        week.setCapacityHours(dto.getCapacityHours());
        week.setStatus("DRAFT");
        // 乐观锁字段必须显式落 0，避免首次 update 时版本参数为空
        week.setVersion(0);
        weekPlanMapper.insert(week);
        return weekPlanMapper.selectWeekPlan(week.getId());
    }

    @Override
    public List<WeekPlanVO> listWeeks(Long projectId, Long memberId, LocalDate weekStart) {
        List<WeekPlanVO> plans = weekPlanMapper.selectWeekPlans(projectId, memberId, weekStart);
        fillWeekItems(plans);
        return plans;
    }

    @Override
    public WeekPlanVO getWeek(Long weekId) {
        WeekPlanVO vo = weekPlanMapper.selectWeekPlan(weekId);
        if (vo == null) {
            throw BusinessException.notFound("周计划不存在");
        }
        vo.setItems(planItemMapper.selectByPlan(LEVEL_WEEK, weekId));
        return vo;
    }

    @Override
    @Transactional
    public PlanItemVO addTaskToWeek(Long weekId, PlanItemAddDTO dto) {
        WeekPlanEntity week = requireWeek(weekId);
        requireTaskInProject(dto.getTaskId(), week.getProjectId());
        // 同一任务不可重复排进同一计划，唯一键兜底，这里先给业务提示
        if (findItem(LEVEL_WEEK, weekId, dto.getTaskId()) != null) {
            throw BusinessException.conflict("任务已在本周计划中");
        }
        // 新条目工时 + 已排工时不得超过周计划工时，未设置上限则不校验
        checkHoursLimit(LEVEL_WEEK, weekId, dto.getPlannedHours(), week.getPlannedHours());
        PlanItemEntity item = new PlanItemEntity();
        item.setProjectId(week.getProjectId());
        item.setPlanLevel(LEVEL_WEEK);
        item.setPlanId(weekId);
        item.setTaskId(dto.getTaskId());
        item.setMemberId(week.getMemberId());
        item.setPlannedHours(dto.getPlannedHours());
        item.setSortNo(dto.getSortNo());
        planItemMapper.insert(item);
        return findItem(LEVEL_WEEK, weekId, dto.getTaskId());
    }

    @Override
    @Transactional
    public void removeTaskFromWeek(Long weekId, Long taskId) {
        requireWeek(weekId);
        planItemMapper.deleteByPlanAndTask(LEVEL_WEEK, weekId, taskId);
    }

    @Override
    @Transactional
    public void publishWeek(Long weekId) {
        WeekPlanEntity week = requireWeek(weekId);
        // 库内状态枚举是 DRAFT/SUBMITTED/REVIEWED，发布即置 SUBMITTED
        if (!"DRAFT".equals(week.getStatus())) {
            throw BusinessException.conflict("周计划已发布，不能重复发布");
        }
        // 不用 updateById：实体带 @Version，BaseMapper 生成的乐观锁参数与自定义
        // MyBatis 拦截器组合时会缺 MP_OPTLOCK_VERSION_ORIGINAL，直接显式按版本更新。
        int updated = weekPlanMapper.publishWeek(week.getId(),
                week.getVersion() == null ? 0 : week.getVersion());
        if (updated == 0) {
            throw BusinessException.conflict("周计划已被修改，请刷新后重试");
        }
    }

    @Override
    @Transactional
    public DailyPlanVO generateDaily(DailyPlanGenerateDTO dto) {
        Long memberId = UserContext.tenantMemberId();
        WeekPlanEntity week = dto.getWeekPlanId() == null ? null : weekPlanMapper.selectById(dto.getWeekPlanId());
        if (week == null) {
            throw BusinessException.notFound("周计划不存在");
        }
        // 只能从本人的周计划生成日计划
        if (!memberId.equals(week.getMemberId())) {
            throw BusinessException.forbidden("只能从本人的周计划生成日计划");
        }
        // 计划日期必须落在周计划的七天范围内
        if (dto.getPlanDate().isBefore(week.getWeekStart())
                || dto.getPlanDate().isAfter(week.getWeekStart().plusDays(6))) {
            throw BusinessException.conflict("日期不在本周范围内");
        }
        // 成员 × 天唯一
        if (dailyPlanMapper.selectByMemberAndDate(memberId, dto.getPlanDate()) != null) {
            throw BusinessException.conflict("当日计划已存在");
        }
        DailyPlanEntity daily = new DailyPlanEntity();
        daily.setWeekPlanId(week.getId());
        daily.setMemberId(memberId);
        daily.setPlanDate(dto.getPlanDate());
        // 日计划工时沿用周计划，本人可在提交日报时修正
        daily.setPlannedHours(week.getPlannedHours());
        daily.setStatus("DRAFT");
        dailyPlanMapper.insert(daily);
        // 把周条目复制为日条目，当天照单执行
        List<PlanItemVO> weekItems = planItemMapper.selectByPlan(LEVEL_WEEK, week.getId());
        for (PlanItemVO weekItem : weekItems) {
            PlanItemEntity item = new PlanItemEntity();
            item.setProjectId(week.getProjectId());
            item.setPlanLevel(LEVEL_DAY);
            item.setPlanId(daily.getId());
            item.setTaskId(weekItem.getTaskId());
            item.setMemberId(memberId);
            item.setPlannedHours(weekItem.getPlannedHours());
            item.setSortNo(weekItem.getSortNo());
            planItemMapper.insert(item);
        }
        return dailyPlanMapper.selectDailyPlan(daily.getId());
    }

    @Override
    @Transactional
    public PlanItemVO addTaskToDay(Long dailyId, PlanItemAddDTO dto) {
        DailyPlanEntity daily = requireDaily(dailyId);
        // 已提交/已锁定的日报不能改
        if ("LOCKED".equals(daily.getStatus()) || "SUBMITTED".equals(daily.getStatus())) {
            throw BusinessException.conflict("日报已提交锁定，不能修改");
        }
        // 日计划挂在周下，任务必须属于周计划所属项目
        WeekPlanEntity week = requireWeek(daily.getWeekPlanId());
        requireTaskInProject(dto.getTaskId(), week.getProjectId());
        if (findItem(LEVEL_DAY, dailyId, dto.getTaskId()) != null) {
            throw BusinessException.conflict("任务已在当日计划中");
        }
        checkHoursLimit(LEVEL_DAY, dailyId, dto.getPlannedHours(), daily.getPlannedHours());
        PlanItemEntity item = new PlanItemEntity();
        item.setProjectId(week.getProjectId());
        item.setPlanLevel(LEVEL_DAY);
        item.setPlanId(dailyId);
        item.setTaskId(dto.getTaskId());
        item.setMemberId(daily.getMemberId());
        item.setPlannedHours(dto.getPlannedHours());
        item.setSortNo(dto.getSortNo());
        planItemMapper.insert(item);
        return findItem(LEVEL_DAY, dailyId, dto.getTaskId());
    }

    @Override
    @Transactional
    public DailyPlanVO submitDaily(Long dailyId, DailyPlanSubmitDTO dto) {
        DailyPlanEntity daily = requireDaily(dailyId);
        if ("LOCKED".equals(daily.getStatus())) {
            throw BusinessException.conflict("日报已提交，不能重复提交");
        }
        if (dto != null) {
            if (dto.getReport() != null) {
                daily.setReport(dto.getReport());
            }
            if (dto.getActualHours() != null) {
                daily.setActualHours(dto.getActualHours());
            }
            // 客户端带版本号则以客户端为准做并发校验
            if (dto.getVersion() != null) {
                daily.setVersion(dto.getVersion());
            }
        }
        // 提交即锁定当天
        daily.setStatus("LOCKED");
        if (dailyPlanMapper.updateDailyPlan(daily) == 0) {
            throw BusinessException.conflict("日报已被他人修改，请刷新后重试");
        }
        return dailyPlanMapper.selectDailyPlan(dailyId);
    }

    @Override
    @Transactional
    public DailyPlanVO unlockDaily(Long dailyId) {
        DailyPlanEntity daily = requireDaily(dailyId);
        if (daily.getWeekPlanId() == null) {
            throw BusinessException.badRequest("该日计划未关联周计划");
        }
        // 只有项目负责人能解锁，只解锁不代填
        WeekPlanEntity week = requireWeek(daily.getWeekPlanId());
        Long ownerId = projectMapper.selectProjectDetail(week.getProjectId()).getOwnerMemberId();
        if (!UserContext.tenantMemberId().equals(ownerId)) {
            throw BusinessException.forbidden("只有项目负责人可以解锁日报");
        }
        if (!"LOCKED".equals(daily.getStatus())) {
            throw BusinessException.conflict("日报未锁定，无需解锁");
        }
        // 解锁回草稿，成员可改后重新提交
        daily.setStatus("DRAFT");
        if (dailyPlanMapper.updateDailyPlan(daily) == 0) {
            throw BusinessException.conflict("日报已被他人修改，请刷新后重试");
        }
        return dailyPlanMapper.selectDailyPlan(dailyId);
    }

    @Override
    public List<DailyPlanVO> listDaily(Long memberId, LocalDate from, LocalDate to) {
        List<DailyPlanVO> plans = dailyPlanMapper.selectDailyPlans(memberId, from, to);
        fillDailyItems(plans);
        return plans;
    }

    @Override
    public Map<String, Object> listPlans(Long projectId, Long memberId, LocalDate weekStart,
                                         LocalDate from, LocalDate to) {
        // 日计划只能按成员查，未传成员则看本人
        Long memberForDaily = memberId != null ? memberId : UserContext.tenantMemberId();
        List<WeekPlanVO> weeks = weekPlanMapper.selectWeekPlans(projectId, memberId, weekStart);
        fillWeekItems(weeks);
        List<DailyPlanVO> dailies = dailyPlanMapper.selectDailyPlans(memberForDaily, from, to);
        fillDailyItems(dailies);
        Map<String, Object> result = new HashMap<>();
        result.put("weeks", weeks);
        result.put("dailies", dailies);
        return result;
    }

    // 周计划必须存在（租户隔离由拦截器兜底，跨租户查不到即不存在）
    private WeekPlanEntity requireWeek(Long weekId) {
        if (weekId == null) {
            throw BusinessException.notFound("周计划不存在");
        }
        WeekPlanEntity week = weekPlanMapper.selectById(weekId);
        if (week == null) {
            throw BusinessException.notFound("周计划不存在");
        }
        return week;
    }

    private DailyPlanEntity requireDaily(Long dailyId) {
        if (dailyId == null) {
            throw BusinessException.notFound("日计划不存在");
        }
        DailyPlanEntity daily = dailyPlanMapper.selectById(dailyId);
        if (daily == null) {
            throw BusinessException.notFound("日计划不存在");
        }
        return daily;
    }

    // 任务必须存在，且必须属于计划所属项目
    private TaskEntity requireTaskInProject(Long taskId, Long projectId) {
        TaskEntity task = taskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("任务不存在");
        }
        if (!projectId.equals(task.getProjectId())) {
            throw BusinessException.badRequest("任务不属于该项目");
        }
        return task;
    }

    // 在计划条目里找指定任务，找不到返回 null
    private PlanItemVO findItem(String planLevel, Long planId, Long taskId) {
        List<PlanItemVO> items = planItemMapper.selectByPlan(planLevel, planId);
        for (PlanItemVO item : items) {
            if (taskId.equals(item.getTaskId())) {
                return item;
            }
        }
        return null;
    }

    // 工时上限校验：已排工时 + 新增工时不得超过计划工时
    private void checkHoursLimit(String planLevel, Long planId, BigDecimal addingHours, BigDecimal planHours) {
        if (planHours == null) {
            return;
        }
        BigDecimal existing = planItemMapper.sumPlannedHours(planLevel, planId);
        BigDecimal adding = addingHours == null ? BigDecimal.ZERO : addingHours;
        if (existing.add(adding).compareTo(planHours) > 0) {
            throw BusinessException.badRequest("计划工时超限");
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

    private void fillDailyItems(List<DailyPlanVO> plans) {
        if (plans == null) {
            return;
        }
        for (DailyPlanVO plan : plans) {
            plan.setItems(planItemMapper.selectByPlan(LEVEL_DAY, plan.getId()));
        }
    }
}
