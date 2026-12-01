package com.teamcollab.service.taskmodule.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.TaskDelayApplyDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.taskmodule.TaskDelayApplyMapper;
import com.teamcollab.mapper.taskmodule.TaskEventMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.pojo.entity.TaskDelayApplyEntity;
import com.teamcollab.pojo.entity.TaskEntity;
import com.teamcollab.pojo.entity.TaskEventEntity;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.service.taskmodule.TaskDelayService;
import com.teamcollab.vo.ProjectVO;
import com.teamcollab.vo.TaskDelayApplyVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 延期申请服务：审批通过与任务截止日在同一事务内落地
@Service
public class TaskDelayServiceImpl implements TaskDelayService {

    private static final int MAX_DELAY_DAYS = 7;
    private static final int MAX_APPROVED_TIMES = 2;

    private final TaskMapper taskMapper;
    private final TaskDelayApplyMapper taskDelayApplyMapper;
    private final TaskEventMapper taskEventMapper;
    private final ProjectMapper projectMapper;
    private final OutboxService outboxService;

    public TaskDelayServiceImpl(TaskMapper taskMapper,
                                TaskDelayApplyMapper taskDelayApplyMapper,
                                TaskEventMapper taskEventMapper,
                                ProjectMapper projectMapper,
                                OutboxService outboxService) {
        this.taskMapper = taskMapper;
        this.taskDelayApplyMapper = taskDelayApplyMapper;
        this.taskEventMapper = taskEventMapper;
        this.projectMapper = projectMapper;
        this.outboxService = outboxService;
    }

    @Override
    @Transactional
    public TaskDelayApplyVO apply(Long taskId, TaskDelayApplyDTO dto) {
        TaskEntity task = taskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("任务不存在");
        }
        LocalDate originalDue = task.getDueDate();
        if (originalDue == null) {
            throw BusinessException.conflict("任务未设置截止日期，无法申请延期");
        }
        if (!dto.getNewDue().isAfter(originalDue)) {
            throw BusinessException.conflict("新的截止日期必须晚于原截止日期");
        }
        long delayDays = ChronoUnit.DAYS.between(originalDue, dto.getNewDue());
        if (delayDays <= 0 || delayDays > MAX_DELAY_DAYS) {
            throw BusinessException.conflict("单次延期不得超过 " + MAX_DELAY_DAYS + " 天");
        }
        // 累计已批准次数达到上限后不再受理
        Integer approvedCount = taskDelayApplyMapper.countApproved(taskId);
        if (approvedCount != null && approvedCount >= MAX_APPROVED_TIMES) {
            throw BusinessException.conflict("累计延期不得超过 " + MAX_APPROVED_TIMES + " 次");
        }
        // 已逾期必须给补救计划
        if (originalDue.isBefore(LocalDate.now()) && isBlank(dto.getRemedyPlan())) {
            throw BusinessException.conflict("任务已逾期，必须填写补救计划");
        }
        Long applicantId = UserContext.tenantMemberId();
        Long approverId = resolveApprover(task, applicantId);

        List<TaskDelayApplyEntity> existing = taskDelayApplyMapper.selectByTaskId(taskId);
        TaskDelayApplyEntity apply = new TaskDelayApplyEntity();
        apply.setTenantId(UserContext.tenantId());
        apply.setApplyNo(generateApplyNo());
        apply.setTaskId(taskId);
        apply.setApplicantId(applicantId);
        apply.setOriginalDue(originalDue);
        apply.setNewDue(dto.getNewDue());
        apply.setDelayDays((int) delayDays);
        apply.setApplyTimes(existing.size() + 1);
        apply.setReason(dto.getReason());
        apply.setRemedyPlan(dto.getRemedyPlan());
        apply.setApproverId(approverId);
        apply.setStatus("PENDING");
        apply.setAppliedTime(LocalDateTime.now());
        taskDelayApplyMapper.insert(apply);
        return toVO(apply);
    }

    @Override
    public List<TaskDelayApplyVO> list(Long taskId) {
        List<TaskDelayApplyVO> result = new ArrayList<>();
        for (TaskDelayApplyEntity entity : taskDelayApplyMapper.selectByTaskId(taskId)) {
            result.add(toVO(entity));
        }
        return result;
    }

    @Override
    @Transactional
    public void approve(Long applyId) {
        TaskDelayApplyEntity apply = requirePending(applyId);
        TaskEntity task = taskMapper.selectById(apply.getTaskId());
        if (task == null) {
            throw BusinessException.notFound("任务不存在");
        }
        task.setDueDate(apply.getNewDue());
        int rows = taskMapper.updateTask(task);
        if (rows == 0) {
            throw BusinessException.conflict("任务已被他人修改，请刷新后重试");
        }
        apply.setStatus("APPROVED");
        apply.setApprovedTime(LocalDateTime.now());
        // 记录实际操作审批人，但不能与申请人相同（库内有校验）
        Long operatorId = UserContext.tenantMemberId();
        if (!operatorId.equals(apply.getApplicantId())) {
            apply.setApproverId(operatorId);
        }
        taskDelayApplyMapper.updateById(apply);

        writeEvent(task, "DELAY", String.valueOf(apply.getOriginalDue()),
                String.valueOf(apply.getNewDue()), "延期 " + apply.getDelayDays() + " 天");
    }

    @Override
    @Transactional
    public void reject(Long applyId, String rejectReason) {
        TaskDelayApplyEntity apply = requirePending(applyId);
        apply.setStatus("REJECTED");
        apply.setRejectReason(rejectReason);
        apply.setApprovedTime(LocalDateTime.now());
        Long operatorId = UserContext.tenantMemberId();
        if (!operatorId.equals(apply.getApplicantId())) {
            apply.setApproverId(operatorId);
        }
        taskDelayApplyMapper.updateById(apply);
    }

    // 审批人优先取任务验收人，若与申请人相同则回落到项目负责人
    private Long resolveApprover(TaskEntity task, Long applicantId) {
        Long approverId = task.getVerifierId();
        if (approverId == null || approverId.equals(applicantId)) {
            ProjectVO project = projectMapper.selectProjectDetail(task.getProjectId());
            approverId = project == null ? null : project.getOwnerMemberId();
        }
        if (approverId == null || approverId.equals(applicantId)) {
            throw BusinessException.conflict("审批人不能与申请人相同");
        }
        return approverId;
    }

    private TaskDelayApplyEntity requirePending(Long applyId) {
        TaskDelayApplyEntity apply = taskDelayApplyMapper.selectById(applyId);
        if (apply == null) {
            throw BusinessException.notFound("延期申请不存在");
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw BusinessException.conflict("该延期申请已处理");
        }
        return apply;
    }

    private void writeEvent(TaskEntity task, String action, String beforeValue, String afterValue, String note) {
        Long operatorId = UserContext.tenantMemberId();
        TaskEventEntity event = new TaskEventEntity();
        event.setTenantId(UserContext.tenantId());
        event.setTaskId(task.getId());
        event.setEventType(action);
        event.setOperatorId(operatorId);
        event.setBeforeValue(beforeValue);
        event.setAfterValue(afterValue);
        event.setDetail(note);
        event.setCreateTime(LocalDateTime.now());
        taskEventMapper.insert(event);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskId", task.getId());
        payload.put("fromStatus", beforeValue);
        payload.put("toStatus", afterValue);
        payload.put("operatorId", operatorId);
        outboxService.append("TASK", String.valueOf(task.getId()), action,
                "task.task." + action.toLowerCase(), payload);
    }

    private String generateApplyNo() {
        String prefix = "DLY-" + LocalDate.now().getYear() + "-";
        QueryWrapper<TaskDelayApplyEntity> wrapper = new QueryWrapper<>();
        wrapper.likeRight("apply_no", prefix);
        Long count = taskDelayApplyMapper.selectCount(wrapper);
        long sequence = (count == null ? 0L : count) + 1L;
        return prefix + String.format("%03d", sequence);
    }

    private TaskDelayApplyVO toVO(TaskDelayApplyEntity entity) {
        TaskDelayApplyVO vo = new TaskDelayApplyVO();
        vo.setId(entity.getId());
        vo.setApplyNo(entity.getApplyNo());
        vo.setTaskId(entity.getTaskId());
        vo.setApplicantId(entity.getApplicantId());
        vo.setOriginalDue(entity.getOriginalDue());
        vo.setNewDue(entity.getNewDue());
        vo.setDelayDays(entity.getDelayDays());
        vo.setApplyTimes(entity.getApplyTimes());
        vo.setReason(entity.getReason());
        vo.setRemedyPlan(entity.getRemedyPlan());
        vo.setApproverId(entity.getApproverId());
        vo.setStatus(entity.getStatus());
        vo.setRejectReason(entity.getRejectReason());
        vo.setAppliedTime(entity.getAppliedTime());
        vo.setApprovedTime(entity.getApprovedTime());
        return vo;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
