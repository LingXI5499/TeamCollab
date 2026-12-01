package com.teamcollab.service.project;

import com.teamcollab.dto.ProjectApplyDTO;
import com.teamcollab.dto.ProjectCreateDTO;
import com.teamcollab.dto.ProjectUpdateDTO;
import com.teamcollab.vo.ProjectApplyVO;
import com.teamcollab.vo.ProjectTemplateVO;
import com.teamcollab.vo.ProjectVO;

import java.util.List;

// 项目：模板、列表/详情、创建、修改、归档、申请与审批
public interface ProjectService {

    List<ProjectTemplateVO> listTemplates();

    List<ProjectVO> listProjects(Long cursorId, String keyword, String status, Integer limit);

    ProjectVO getProject(Long id);

    ProjectVO createProject(ProjectCreateDTO dto);

    ProjectVO updateProject(Long id, ProjectUpdateDTO dto);

    void archiveProject(Long id);

    ProjectApplyVO apply(ProjectApplyDTO dto);

    List<ProjectApplyVO> listApplies(String status);

    ProjectVO approveApply(Long id);

    void rejectApply(Long id, String reason);
}
