package com.teamcollab.service.project;

import com.teamcollab.dto.ProjectMemberRoleDTO;
import com.teamcollab.vo.ProjectMemberVO;
import com.teamcollab.vo.ProjectRoleVO;

import java.util.List;

// 项目成员：成员列表、项目角色分配、项目角色列表
public interface ProjectMemberService {

    List<ProjectMemberVO> listMembers(Long projectId);

    void assignRoles(Long projectId, Long memberId, ProjectMemberRoleDTO dto);

    List<ProjectRoleVO> listRoles(Long projectId);
}
