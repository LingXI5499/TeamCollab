package com.teamcollab.service.project;

import com.teamcollab.dto.PhaseAcceptDTO;
import com.teamcollab.dto.PhaseCreateDTO;
import com.teamcollab.vo.PhaseVO;

import java.util.List;

// 项目阶段：新建、提交验收、验收/驳回、复盘文档
public interface PhaseService {

    List<PhaseVO> listPhases(Long projectId);

    void createPhase(Long projectId, PhaseCreateDTO dto);

    void submitPhase(Long phaseId);

    void acceptPhase(Long phaseId, PhaseAcceptDTO dto);

    Long generateRetrospective(Long phaseId);
}
