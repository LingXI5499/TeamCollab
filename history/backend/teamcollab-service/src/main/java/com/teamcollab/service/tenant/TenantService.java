package com.teamcollab.service.tenant;

import com.teamcollab.dto.InvitationAcceptDTO;
import com.teamcollab.dto.TeamInviteDTO;
import com.teamcollab.dto.TeamMemberStatusDTO;
import com.teamcollab.dto.TeamMemberUpdateDTO;
import com.teamcollab.dto.TeamRoleUpdateDTO;
import com.teamcollab.vo.InvitationPreviewVO;
import com.teamcollab.vo.InvitationVO;
import com.teamcollab.vo.TeamMemberVO;
import com.teamcollab.vo.TeamVO;

import java.util.List;

// 团队与成员：详情、成员列表、邀请、席位、角色、移除
public interface TenantService {

    TeamVO getTeam(Long teamId);

    List<TeamMemberVO> listMembers(Long teamId, String keyword);

    TeamMemberVO getMember(Long teamId, Long memberId);

    void updateMember(Long teamId, Long memberId, TeamMemberUpdateDTO dto);

    void updateMemberStatus(Long teamId, Long memberId, TeamMemberStatusDTO dto);

    InvitationVO invite(Long teamId, TeamInviteDTO dto);

    // 公开预览：链接打开先看团队、邮箱、身份与是否过期
    InvitationPreviewVO previewInvitation(String token);

    // 接受邀请：未登录且邮箱未注册时可用姓名+密码开户；已有账号必须先登录
    InvitationVO acceptInvitation(String token, InvitationAcceptDTO dto);

    InvitationVO resendInvitation(String token);

    List<InvitationVO> listInvitations(Long teamId);

    void cancelInvitation(Long teamId, Long invitationId);

    void updateMemberRole(Long teamId, Long memberId, TeamRoleUpdateDTO dto);

    void removeMember(Long teamId, Long memberId);
}
