package com.teamcollab.service.taskmodule.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.TaskAssignDTO;
import com.teamcollab.dto.TaskConditionDTO;
import com.teamcollab.dto.TaskCreateDTO;
import com.teamcollab.dto.TaskReasonDTO;
import com.teamcollab.dto.TaskSubmitDTO;
import com.teamcollab.dto.TaskUpdateDTO;
import com.teamcollab.dto.TaskVerifyDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.project.ProjectPhaseMapper;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.taskmodule.TaskCollaboratorMapper;
import com.teamcollab.mapper.taskmodule.TaskConditionMapper;
import com.teamcollab.mapper.taskmodule.TaskEventMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.pojo.entity.ProjectPhaseEntity;
import com.teamcollab.pojo.entity.TaskCollaboratorEntity;
import com.teamcollab.pojo.entity.TaskConditionEntity;
import com.teamcollab.pojo.entity.TaskEntity;
import com.teamcollab.pojo.entity.TaskEventEntity;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.service.taskmodule.TaskService;
import com.teamcollab.vo.ProjectVO;
import com.teamcollab.vo.TaskConditionVO;
import com.teamcollab.vo.TaskDetailVO;
import com.teamcollab.vo.TaskEventVO;
import com.teamcollab.vo.TaskVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

// 任务服务：所有状态变更统一走 transition，保证事件流与乐观锁不漏写
@Service
public class TaskServiceImpl implements TaskService {

    private static final String STATUS_TODO = "TODO";
    private static final String STATUS_DOING = "DOING";
    private static final String STATUS_BLOCKED = "BLOCKED";
    private static final String STATUS_SUBMITTED = "SUBMITTED";
    private static final String STATUS_DONE = "DONE";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_REOPENED = "REOPENED";

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;

    private final TaskMapper taskMapper;
    private final TaskConditionMapper taskConditionMapper;
    private final TaskCollaboratorMapper taskCollaboratorMapper;
    private final TaskEventMapper taskEventMapper;
    private final ProjectMapper projectMapper;
    private final ProjectPhaseMapper projectPhaseMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final OutboxService outboxService;

    public TaskServiceImpl(TaskMapper taskMapper,
                           TaskConditionMapper taskConditionMapper,
                           TaskCollaboratorMapper taskCollaboratorMapper,
                           TaskEventMapper taskEventMapper,
                           ProjectMapper projectMapper,
                           ProjectPhaseMapper projectPhaseMapper,
                           ProjectMemberMapper projectMemberMapper,
                           OutboxService outboxService) {
        this.taskMapper = taskMapper;
        this.taskConditionMapper = taskConditionMapper;
        this.taskCollaboratorMapper = taskCollaboratorMapper;
        this.taskEventMapper = taskEventMapper;
        this.projectMapper = projectMapper;
        this.projectPhaseMapper = projectPhaseMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.outboxService = outboxService;
    }

    @Override
    @Transactional
    public TaskDetailVO create(TaskCreateDTO dto) {
        // 至少一条必选完成条件，否则提交时无从校验
        boolean hasRequired = false;
        for (TaskConditionDTO condition : dto.getConditions()) {
            if (condition.getRequired() == null || condition.getRequired()) {
                hasRequired = true;
                break;
            }
        }
        if (!hasRequired) {
            throw BusinessException.badRequest("至少填写一条必选完成条件");
        }
        ProjectVO project = projectMapper.selectProjectDetail(dto.getProjectId());
        if (project == null) {
            throw BusinessException.notFound("项目不存在");
        }
        // 负责人必须是在册项目成员
        requireActiveMember(dto.getProjectId(), dto.getAssigneeId());
        Long verifierId = resolveVerifier(project, dto.getPhaseId(), dto.getAssigneeId());

        TaskEntity task = new TaskEntity();
        task.setTenantId(UserContext.tenantId());
        task.setProjectId(dto.getProjectId());
        task.setTaskNo(generateTaskNo());
        task.setPhaseId(dto.getPhaseId());
        task.setTaskTitle(dto.getTaskTitle());
        task.setTaskDesc(dto.getTaskDesc());
        task.setAssigneeId(dto.getAssigneeId());
        task.setCreatorId(UserContext.tenantMemberId());
        task.setVerifierId(verifierId);
        task.setPriority(isBlank(dto.getPriority()) ? "NORMAL" : dto.getPriority());
        task.setStatus(STATUS_TODO);
        task.setDueDate(dto.getDueDate());
        task.setEstimateHours(dto.getEstimateHours());
        task.setLabels(dto.getLabels());
        taskMapper.insert(task);

        saveConditions(task.getId(), dto.getConditions());
        saveCollaborators(task.getId(), dto.getCollaboratorIds());
        writeEvent(task.getId(), "CREATE", null, STATUS_TODO, null);
        return buildDetail(task.getId());
    }

    @Override
    public TaskDetailVO detail(Long id) {
        return buildDetail(id);
    }

    @Override
    @Transactional
    public TaskDetailVO update(Long id, TaskUpdateDTO dto) {
        TaskEntity task = requireTask(id);
        // 条件整体覆盖：先清空再重建，避免遗留旧条件
        if (dto.getConditions() != null) {
            taskConditionMapper.deleteByTaskId(id);
            saveConditions(id, dto.getConditions());
        }
        task.setTaskTitle(dto.getTaskTitle());
        task.setTaskDesc(dto.getTaskDesc());
        task.setPhaseId(dto.getPhaseId());
        if (!isBlank(dto.getPriority())) {
            task.setPriority(dto.getPriority());
        }
        task.setDueDate(dto.getDueDate());
        task.setEstimateHours(dto.getEstimateHours());
        task.setLabels(dto.getLabels());
        persist(task, dto.getVersion(), "UPDATE", task.getStatus(), task.getStatus(), null);
        return buildDetail(id);
    }

    @Override
    @Transactional
    public TaskDetailVO assign(Long id, TaskAssignDTO dto) {
        TaskEntity task = requireTask(id);
        requireActiveMember(task.getProjectId(), dto.getAssigneeId());
        ProjectVO project = projectMapper.selectProjectDetail(task.getProjectId());
        if (project == null) {
            throw BusinessException.notFound("项目不存在");
        }
        Long verifierId = resolveVerifier(project, task.getPhaseId(), dto.getAssigneeId());
        Long previousAssignee = task.getAssigneeId();
        task.setAssigneeId(dto.getAssigneeId());
        task.setVerifierId(verifierId);
        persist(task, dto.getVersion(), "ASSIGN",
                previousAssignee == null ? null : String.valueOf(previousAssignee),
                String.valueOf(dto.getAssigneeId()), null);
        return buildDetail(id);
    }

    @Override
    @Transactional
    public TaskDetailVO start(Long id) {
        return transition(id, STATUS_DOING, "START", null, null, null);
    }

    @Override
    @Transactional
    public TaskDetailVO submit(Long id, TaskSubmitDTO dto) {
        TaskEntity task = requireTask(id);
        if (!STATUS_DOING.equals(task.getStatus())) {
            throw BusinessException.conflict("非法状态流转：" + task.getStatus() + " → " + STATUS_SUBMITTED);
        }
        Set<Long> submitted = dto.getConditionIds() == null ? new HashSet<>() : new HashSet<>(dto.getConditionIds());
        List<TaskConditionEntity> conditions = taskConditionMapper.selectByTaskId(id);
        List<String> missing = new ArrayList<>();
        for (TaskConditionEntity condition : conditions) {
            if (condition.getRequired() != null && condition.getRequired() == 1
                    && !submitted.contains(condition.getId())) {
                missing.add(condition.getContent());
            }
        }
        if (!missing.isEmpty()) {
            throw BusinessException.conflict("必选完成条件未勾选：" + String.join("、", missing));
        }
        // 提交即固化勾选状态
        for (TaskConditionEntity condition : conditions) {
            int checked = submitted.contains(condition.getId()) ? 1 : 0;
            if (condition.getChecked() == null || condition.getChecked() != checked) {
                condition.setChecked(checked);
                taskConditionMapper.updateById(condition);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        return transition(id, STATUS_SUBMITTED, "SUBMIT", null, dto.getVersion(), t -> t.setSubmittedAt(now));
    }

    @Override
    @Transactional
    public TaskDetailVO verify(Long id, TaskVerifyDTO dto) {
        TaskEntity task = requireTask(id);
        requireVerifier(task);
        if (dto.getResult() != null && !"PASS".equalsIgnoreCase(dto.getResult())) {
            throw BusinessException.conflict("验收结果不合法，请使用退回接口");
        }
        LocalDateTime now = LocalDateTime.now();
        return transition(id, STATUS_DONE, "VERIFY", null, dto.getVersion(), t -> {
            t.setVerifiedAt(now);
            t.setCompletedAt(now);
        });
    }

    @Override
    @Transactional
    public TaskDetailVO reject(Long id, TaskReasonDTO dto) {
        requireVerifier(requireTask(id));
        return transition(id, STATUS_REJECTED, "REJECT", dto.getReason(), dto.getVersion(),
                t -> t.setRejectReason(dto.getReason()));
    }

    @Override
    @Transactional
    public TaskDetailVO reopen(Long id) {
        TaskEntity task = requireTask(id);
        if (!STATUS_REJECTED.equals(task.getStatus())) {
            throw BusinessException.conflict("非法状态流转：" + task.getStatus() + " → " + STATUS_REOPENED);
        }
        // 重开要把完成条件全部恢复为未勾选
        for (TaskConditionEntity condition : taskConditionMapper.selectByTaskId(id)) {
            if (condition.getChecked() != null && condition.getChecked() != 0) {
                condition.setChecked(0);
                taskConditionMapper.updateById(condition);
            }
        }
        return transition(id, STATUS_REOPENED, "REOPEN", null, null, null);
    }

    @Override
    @Transactional
    public TaskDetailVO block(Long id, TaskReasonDTO dto) {
        LocalDateTime now = LocalDateTime.now();
        return transition(id, STATUS_BLOCKED, "BLOCK", dto.getReason(), dto.getVersion(), t -> {
            t.setBlockedReason(dto.getReason());
            t.setBlockedAt(now);
        });
    }

    @Override
    @Transactional
    public TaskDetailVO unblock(Long id) {
        TaskEntity task = requireTask(id);
        if (!STATUS_BLOCKED.equals(task.getStatus())) {
            throw BusinessException.conflict("非法状态流转：" + task.getStatus() + " → 解除阻塞");
        }
        String previous = previousStatusBeforeBlock(id);
        return transition(id, previous, "UNBLOCK", null, null, t -> {
            t.setBlockedReason(null);
            t.setBlockedAt(null);
        });
    }

    @Override
    public List<TaskVO> listMyTasks(String status, Boolean overdue, Long cursorId, Integer limit) {
        boolean overdueFlag = overdue != null && overdue;
        return taskMapper.selectMyTasks(UserContext.tenantMemberId(), status, overdueFlag,
                LocalDate.now(), cursorId, normalizeLimit(limit));
    }

    @Override
    public List<TaskVO> listVerifierTasks(Long cursorId, Integer limit) {
        return taskMapper.selectVerifierTasks(UserContext.tenantMemberId(), cursorId, normalizeLimit(limit));
    }

    @Override
    public List<TaskVO> listProjectTasks(Long projectId, String status, Long phaseId, Long cursorId, Integer limit) {
        return taskMapper.selectProjectTasks(projectId, status, phaseId, cursorId, normalizeLimit(limit));
    }

    @Override
    public List<TaskVO> listOverdueTasks(Long assigneeId, Long projectId, Integer limit) {
        return taskMapper.selectOverdueTasks(assigneeId, projectId, LocalDate.now(), normalizeLimit(limit));
    }

    // 唯一的状态机入口：校验流转、执行副作用、带版本落库、写事件与 outbox
    private TaskDetailVO transition(Long taskId, String toStatus, String action, String note,
                                    Integer version, Consumer<TaskEntity> sideEffect) {
        TaskEntity task = requireTask(taskId);
        String fromStatus = task.getStatus();
        if (!isTransitionAllowed(fromStatus, toStatus)) {
            throw BusinessException.conflict("非法状态流转：" + fromStatus + " → " + toStatus);
        }
        if (sideEffect != null) {
            sideEffect.accept(task);
        }
        task.setStatus(toStatus);
        persist(task, version, action, fromStatus, toStatus, note);
        return buildDetail(taskId);
    }

    // 带版本更新，影响行数为 0 视为并发冲突；成功后补事件流与 outbox
    private void persist(TaskEntity task, Integer version, String action,
                         String beforeValue, String afterValue, String note) {
        if (version != null && !version.equals(task.getVersion())) {
            throw BusinessException.conflict("任务已被他人修改，请刷新后重试");
        }
        int rows = taskMapper.updateTask(task);
        if (rows == 0) {
            throw BusinessException.conflict("任务已被他人修改，请刷新后重试");
        }
        writeEvent(task.getId(), action, beforeValue, afterValue, note);
    }

    private void writeEvent(Long taskId, String action, String beforeValue, String afterValue, String note) {
        Long operatorId = UserContext.tenantMemberId();
        TaskEventEntity event = new TaskEventEntity();
        event.setTenantId(UserContext.tenantId());
        event.setTaskId(taskId);
        event.setEventType(action);
        event.setOperatorId(operatorId);
        event.setBeforeValue(beforeValue);
        event.setAfterValue(afterValue);
        event.setDetail(note);
        event.setCreateTime(LocalDateTime.now());
        taskEventMapper.insert(event);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskId", taskId);
        if (beforeValue != null) {
            payload.put("fromStatus", beforeValue);
        }
        payload.put("toStatus", afterValue);
        payload.put("operatorId", operatorId);
        outboxService.append("TASK", String.valueOf(taskId), action,
                "task.task." + action.toLowerCase(), payload);
    }

    private TaskDetailVO buildDetail(Long taskId) {
        TaskDetailVO detail = taskMapper.selectTaskDetail(taskId);
        if (detail == null) {
            throw BusinessException.notFound("任务不存在");
        }
        List<TaskConditionVO> conditionVOs = new ArrayList<>();
        for (TaskConditionEntity entity : taskConditionMapper.selectByTaskId(taskId)) {
            TaskConditionVO vo = new TaskConditionVO();
            vo.setId(entity.getId());
            vo.setContent(entity.getContent());
            vo.setRequired(entity.getRequired());
            vo.setChecked(entity.getChecked());
            vo.setSortNo(entity.getSortNo());
            conditionVOs.add(vo);
        }
        detail.setConditions(conditionVOs);
        detail.setEvents(taskEventMapper.selectByTaskId(taskId));
        detail.setCollaboratorIds(taskCollaboratorMapper.selectMemberIds(taskId));
        return detail;
    }

    private void saveConditions(Long taskId, List<TaskConditionDTO> conditions) {
        int sortNo = 10;
        for (TaskConditionDTO dto : conditions) {
            TaskConditionEntity entity = new TaskConditionEntity();
            entity.setTenantId(UserContext.tenantId());
            entity.setTaskId(taskId);
            entity.setContent(dto.getContent());
            entity.setRequired(dto.getRequired() == null || dto.getRequired() ? 1 : 0);
            entity.setChecked(0);
            entity.setSortNo(sortNo);
            sortNo += 10;
            taskConditionMapper.insert(entity);
        }
    }

    private void saveCollaborators(Long taskId, List<Long> memberIds) {
        if (memberIds == null || memberIds.isEmpty()) {
            return;
        }
        Set<Long> seen = new HashSet<>();
        for (Long memberId : memberIds) {
            if (memberId == null || !seen.add(memberId)) {
                continue;
            }
            TaskCollaboratorEntity entity = new TaskCollaboratorEntity();
            entity.setTenantId(UserContext.tenantId());
            entity.setTaskId(taskId);
            entity.setMemberId(memberId);
            entity.setCreateTime(LocalDateTime.now());
            taskCollaboratorMapper.insert(entity);
        }
    }

    // 验收人策略：阶段负责人优先，缺省回落到项目负责人；指定模式取默认验收人
    private Long resolveVerifier(ProjectVO project, Long phaseId, Long assigneeId) {
        String policy = project.getVerifierPolicy();
        Long verifierId = null;
        if ("PHASE_OWNER".equals(policy)) {
            if (phaseId != null) {
                ProjectPhaseEntity phase = projectPhaseMapper.selectById(phaseId);
                if (phase != null) {
                    verifierId = phase.getOwnerMemberId();
                }
            }
            if (verifierId == null) {
                verifierId = project.getOwnerMemberId();
            }
        } else if ("PROJECT_OWNER".equals(policy) || isBlank(policy)) {
            verifierId = project.getOwnerMemberId();
        } else if ("DESIGNATED".equals(policy)) {
            verifierId = project.getDefaultVerifierMemberId();
            if (verifierId == null) {
                throw BusinessException.conflict("项目未配置默认验收人，请联系项目负责人");
            }
        } else {
            // 策略缺失或未知时兜底为项目负责人
            verifierId = project.getOwnerMemberId();
        }
        if (verifierId != null && verifierId.equals(assigneeId)) {
            throw BusinessException.conflict("验收人不能是任务负责人本人");
        }
        return verifierId;
    }

    private void requireActiveMember(Long projectId, Long memberId) {
        ProjectMemberEntity member = projectMemberMapper.selectMember(projectId, memberId);
        if (member == null) {
            throw BusinessException.conflict("负责人必须是项目在册成员");
        }
    }

    // 只有任务验收人能验收或退回
    private void requireVerifier(TaskEntity task) {
        Long verifierId = task.getVerifierId();
        if (verifierId != null && !verifierId.equals(UserContext.tenantMemberId())) {
            throw BusinessException.forbidden("只有任务验收人可以执行验收");
        }
    }

    private TaskEntity requireTask(Long id) {
        TaskEntity task = taskMapper.selectById(id);
        if (task == null) {
            throw BusinessException.notFound("任务不存在");
        }
        return task;
    }

    // 解除阻塞时从事件流里找回阻塞前状态
    private String previousStatusBeforeBlock(Long taskId) {
        List<TaskEventVO> events = taskEventMapper.selectByTaskId(taskId);
        for (int i = events.size() - 1; i >= 0; i--) {
            TaskEventVO event = events.get(i);
            if ("BLOCK".equals(event.getEventType()) && event.getBeforeValue() != null) {
                return event.getBeforeValue();
            }
        }
        return STATUS_TODO;
    }

    private boolean isTransitionAllowed(String fromStatus, String toStatus) {
        if (STATUS_TODO.equals(fromStatus) && STATUS_DOING.equals(toStatus)) {
            return true;
        }
        if (STATUS_REOPENED.equals(fromStatus) && STATUS_DOING.equals(toStatus)) {
            return true;
        }
        if (STATUS_DOING.equals(fromStatus) && STATUS_SUBMITTED.equals(toStatus)) {
            return true;
        }
        if (STATUS_SUBMITTED.equals(fromStatus) && STATUS_DONE.equals(toStatus)) {
            return true;
        }
        if (STATUS_SUBMITTED.equals(fromStatus) && STATUS_REJECTED.equals(toStatus)) {
            return true;
        }
        if (STATUS_REJECTED.equals(fromStatus) && STATUS_REOPENED.equals(toStatus)) {
            return true;
        }
        if ((STATUS_TODO.equals(fromStatus) || STATUS_DOING.equals(fromStatus))
                && STATUS_BLOCKED.equals(toStatus)) {
            return true;
        }
        if (STATUS_BLOCKED.equals(fromStatus)
                && (STATUS_TODO.equals(toStatus) || STATUS_DOING.equals(toStatus))) {
            return true;
        }
        return false;
    }

    private String generateTaskNo() {
        String prefix = "TSK-" + LocalDate.now().getYear() + "-";
        QueryWrapper<TaskEntity> wrapper = new QueryWrapper<>();
        wrapper.likeRight("task_no", prefix);
        Long count = taskMapper.selectCount(wrapper);
        long sequence = (count == null ? 0L : count) + 1L;
        return prefix + String.format("%03d", sequence);
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
