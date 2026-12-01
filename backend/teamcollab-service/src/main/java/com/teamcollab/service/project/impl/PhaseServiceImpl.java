package com.teamcollab.service.project.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.PhaseAcceptDTO;
import com.teamcollab.dto.PhaseCreateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.PhaseAcceptanceMapper;
import com.teamcollab.mapper.project.ProjectDocMapper;
import com.teamcollab.mapper.project.ProjectPhaseMapper;
import com.teamcollab.pojo.entity.PhaseAcceptanceEntity;
import com.teamcollab.pojo.entity.ProjectDocEntity;
import com.teamcollab.pojo.entity.ProjectPhaseEntity;
import com.teamcollab.service.project.PhaseService;
import com.teamcollab.vo.PhaseAcceptanceVO;
import com.teamcollab.vo.PhaseVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// 项目阶段：提交验收由阶段负责人发起，验收人不能是提交人本人
@Service
public class PhaseServiceImpl implements PhaseService {

    private final ProjectPhaseMapper projectPhaseMapper;
    private final PhaseAcceptanceMapper phaseAcceptanceMapper;
    private final ProjectDocMapper projectDocMapper;

    public PhaseServiceImpl(ProjectPhaseMapper projectPhaseMapper,
                            PhaseAcceptanceMapper phaseAcceptanceMapper,
                            ProjectDocMapper projectDocMapper) {
        this.projectPhaseMapper = projectPhaseMapper;
        this.phaseAcceptanceMapper = phaseAcceptanceMapper;
        this.projectDocMapper = projectDocMapper;
    }

    @Override
    public List<PhaseVO> listPhases(Long projectId) {
        return projectPhaseMapper.selectPhaseList(projectId);
    }

    @Override
    @Transactional
    public void createPhase(Long projectId, PhaseCreateDTO dto) {
        ProjectPhaseEntity phase = new ProjectPhaseEntity();
        phase.setTenantId(UserContext.tenantId());
        phase.setProjectId(projectId);
        phase.setPhaseName(dto.getPhaseName());
        phase.setSortNo(dto.getSortNo() == null ? 100 : dto.getSortNo());
        phase.setStartDate(dto.getStartDate());
        phase.setEndDate(dto.getEndDate());
        phase.setOwnerMemberId(dto.getOwnerMemberId());
        phase.setStatus("PENDING");
        phase.setAcceptStatus("NONE");
        projectPhaseMapper.insert(phase);
    }

    @Override
    @Transactional
    public void submitPhase(Long phaseId) {
        ProjectPhaseEntity phase = requirePhase(phaseId);
        if ("DONE".equals(phase.getStatus()) || "DONE".equals(phase.getAcceptStatus())) {
            throw BusinessException.conflict("阶段已完成，不能重复提交");
        }
        if ("SUBMITTED".equals(phase.getAcceptStatus())) {
            throw BusinessException.conflict("阶段已提交验收，请等待验收");
        }
        // 验收状态由 accept_status 承载，status 继续表示阶段进度
        phase.setAcceptStatus("SUBMITTED");
        projectPhaseMapper.updateById(phase);
    }

    @Override
    @Transactional
    public void acceptPhase(Long phaseId, PhaseAcceptDTO dto) {
        ProjectPhaseEntity phase = requirePhase(phaseId);
        Long approverId = UserContext.tenantMemberId();
        Long applicantId = resolveApplicant(phase);
        if (applicantId.equals(approverId)) {
            throw BusinessException.conflict("不能验收自己提交的阶段");
        }
        boolean pass = "PASS".equalsIgnoreCase(dto.getResult())
                || "APPROVED".equalsIgnoreCase(dto.getResult());
        Integer maxRound = phaseAcceptanceMapper.selectMaxRound(phaseId);
        int round = (maxRound == null ? 0 : maxRound) + 1;
        LocalDateTime now = LocalDateTime.now();

        // 验收单按轮次追加，历史轮次不覆盖
        PhaseAcceptanceEntity acceptance = new PhaseAcceptanceEntity();
        acceptance.setTenantId(UserContext.tenantId());
        acceptance.setPhaseId(phaseId);
        acceptance.setRound(round);
        acceptance.setApplicantId(applicantId);
        acceptance.setApproverId(approverId);
        acceptance.setResult(pass ? "APPROVED" : "REJECTED");
        acceptance.setReason(dto.getReason());
        acceptance.setAppliedAt(now);
        acceptance.setApprovedAt(now);
        phaseAcceptanceMapper.insert(acceptance);

        phase.setAcceptStatus(pass ? "DONE" : "REJECTED");
        if (pass) {
            phase.setStatus("DONE");
        }
        phase.setAcceptedBy(approverId);
        phase.setAcceptedAt(now);
        projectPhaseMapper.updateById(phase);
    }

    @Override
    @Transactional
    public Long generateRetrospective(Long phaseId) {
        ProjectPhaseEntity phase = requirePhase(phaseId);
        Long projectId = phase.getProjectId();
        String title = phase.getPhaseName() + "复盘";
        // 幂等：同一项目下已存在同名复盘文档就直接复用
        ProjectDocEntity existing = projectDocMapper.selectByProjectAndTitle(projectId, title);
        if (existing != null) {
            if (!existing.getId().equals(phase.getRetroProjectDocId())) {
                phase.setRetroProjectDocId(existing.getId());
                projectPhaseMapper.updateById(phase);
            }
            return existing.getId();
        }
        ProjectDocEntity doc = new ProjectDocEntity();
        doc.setTenantId(UserContext.tenantId());
        doc.setProjectId(projectId);
        doc.setParentId(0L);
        doc.setTitle(title);
        doc.setContentMd(buildRetrospectiveMarkdown(title));
        doc.setStatus("DRAFT");
        doc.setVersionNo(1);
        doc.setEditorId(UserContext.require().getPrincipalId());
        doc.setSortNo(100);
        projectDocMapper.insert(doc);

        phase.setRetroProjectDocId(doc.getId());
        projectPhaseMapper.updateById(phase);
        return doc.getId();
    }

    // 提交人优先取最近一轮验收单，其次取阶段负责人
    private Long resolveApplicant(ProjectPhaseEntity phase) {
        List<PhaseAcceptanceVO> acceptances = phaseAcceptanceMapper.selectByPhase(phase.getId());
        Long applicantId = null;
        if (!acceptances.isEmpty()) {
            applicantId = acceptances.get(0).getApplicantId();
        }
        if (applicantId == null) {
            applicantId = phase.getOwnerMemberId();
        }
        if (applicantId == null) {
            throw BusinessException.badRequest("阶段未指定负责人，无法确认提交人");
        }
        return applicantId;
    }

    private ProjectPhaseEntity requirePhase(Long phaseId) {
        ProjectPhaseEntity phase = projectPhaseMapper.selectById(phaseId);
        if (phase == null) {
            throw BusinessException.notFound("阶段不存在");
        }
        return phase;
    }

    // 复盘文档骨架：目标 / 实际 / 延期原因 / 改进项
    private String buildRetrospectiveMarkdown(String title) {
        return "# " + title + "\n\n"
                + "## 目标\n\n"
                + "## 实际\n\n"
                + "## 延期原因\n\n"
                + "## 改进项\n";
    }
}
