package com.teamcollab.service.tenant;

import com.teamcollab.dto.TeamInviteDTO;
import com.teamcollab.dto.TeamRoleUpdateDTO;
import com.teamcollab.vo.InvitationVO;
import com.teamcollab.vo.TeamMemberVO;
import com.teamcollab.vo.TeamVO;

import java.util.List;

// 团队与成员：详情、成员列表、邀请、席位、角色、移除
public interface TenantService {

    TeamVO getTeam(Long teamId);

    List<TeamMemberVO> listMembers(Long teamId, String keyword);

    InvitationVO invite(Long teamId, TeamInviteDTO dto);

    InvitationVO acceptInvitation(String token);

    InvitationVO resendInvitation(String token);

    void updateMemberRole(Long teamId, Long memberId, TeamRoleUpdateDTO dto);

    void removeMember(Long teamId, Long memberId);
}
