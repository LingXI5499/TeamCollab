package com.teamcollab.controller.tenant;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.InvitationAcceptDTO;
import com.teamcollab.dto.TeamInviteDTO;
import com.teamcollab.dto.TeamMemberStatusDTO;
import com.teamcollab.dto.TeamMemberUpdateDTO;
import com.teamcollab.dto.TeamRoleUpdateDTO;
import com.teamcollab.service.tenant.TenantService;
import com.teamcollab.vo.InvitationPreviewVO;
import com.teamcollab.vo.InvitationVO;
import com.teamcollab.vo.TeamMemberVO;
import com.teamcollab.vo.TeamVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 团队与成员接口，路径与 docs/api-design.md §4.1 对齐
@RestController
@RequestMapping("/api")
public class TeamController {

    private final TenantService tenantService;

    public TeamController(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    // 团队详情 + 席位
    @RequirePerm("team:workbench:view")
    @GetMapping("/teams/{id}")
    public TeamVO getTeam(@PathVariable("id") Long id) {
        return tenantService.getTeam(id);
    }

    // 成员列表（团队角色 + 项目角色）
    @RequirePerm("team:member:view")
    @GetMapping("/teams/{id}/members")
    public List<TeamMemberVO> listMembers(@PathVariable("id") Long id,
                                          @RequestParam(value = "keyword", required = false) String keyword) {
        return tenantService.listMembers(id, keyword);
    }

    @RequirePerm("team:member:view")
    @GetMapping("/teams/{id}/members/{memberId}")
    public TeamMemberVO getMember(@PathVariable("id") Long id,
                                  @PathVariable("memberId") Long memberId) {
        return tenantService.getMember(id, memberId);
    }

    // MVP 成员身份固定，只允许 BOSS 改姓名、手机号、部门
    @RequirePerm("team:member:view")
    @PutMapping("/teams/{id}/members/{memberId}")
    public void updateMember(@PathVariable("id") Long id,
                             @PathVariable("memberId") Long memberId,
                             @Valid @RequestBody TeamMemberUpdateDTO dto) {
        tenantService.updateMember(id, memberId, dto);
    }

    // 启用/停用成员；OWNER 由服务层保护，不能被停用
    @RequirePerm("team:member:view")
    @PutMapping("/teams/{id}/members/{memberId}/status")
    public void updateMemberStatus(@PathVariable("id") Long id,
                                   @PathVariable("memberId") Long memberId,
                                   @Valid @RequestBody TeamMemberStatusDTO dto) {
        tenantService.updateMemberStatus(id, memberId, dto);
    }

    // 生成邀请，7 天有效
    @RequirePerm("team:member:invite")
    @PostMapping("/teams/{id}/invitations")
    public InvitationVO invite(@PathVariable("id") Long id,
                               @Valid @RequestBody TeamInviteDTO dto) {
        return tenantService.invite(id, dto);
    }

    // 公开预览邀请：链接打开先展示团队、邮箱与身份，不要求登录
    @GetMapping("/invitations/{token}")
    public InvitationPreviewVO previewInvitation(@PathVariable("token") String token) {
        return tenantService.previewInvitation(token);
    }

    // 接受邀请：登录用户直接加入；未注册邮箱可同时设置姓名和密码开户
    @PostMapping("/invitations/{token}/accept")
    public InvitationVO acceptInvitation(@PathVariable("token") String token,
                                         @Valid @RequestBody(required = false) InvitationAcceptDTO dto) {
        return tenantService.acceptInvitation(token, dto);
    }

    // 重发邀请
    @RequirePerm("team:member:invite")
    @PostMapping("/invitations/{token}/resend")
    public InvitationVO resendInvitation(@PathVariable("token") String token) {
        return tenantService.resendInvitation(token);
    }

    // BOSS 查看待接受/已过期邀请
    @RequirePerm("team:member:invite")
    @GetMapping("/teams/{id}/invitations")
    public List<InvitationVO> listInvitations(@PathVariable("id") Long id) {
        return tenantService.listInvitations(id);
    }

    // 取消邀请，释放邀请名额
    @RequirePerm("team:member:invite")
    @DeleteMapping("/teams/{id}/invitations/{invitationId}")
    public void cancelInvitation(@PathVariable("id") Long id,
                                 @PathVariable("invitationId") Long invitationId) {
        tenantService.cancelInvitation(id, invitationId);
    }

    // 改团队内置身份
    @RequirePerm("team:member:role:assign")
    @PutMapping("/teams/{id}/members/{memberId}/role")
    public void updateMemberRole(@PathVariable("id") Long id,
                                 @PathVariable("memberId") Long memberId,
                                 @Valid @RequestBody TeamRoleUpdateDTO dto) {
        tenantService.updateMemberRole(id, memberId, dto);
    }

    // 移除成员：先校验项目负责人转派
    @RequirePerm("team:member:remove")
    @DeleteMapping("/teams/{id}/members/{memberId}")
    public void removeMember(@PathVariable("id") Long id,
                             @PathVariable("memberId") Long memberId) {
        tenantService.removeMember(id, memberId);
    }
}
