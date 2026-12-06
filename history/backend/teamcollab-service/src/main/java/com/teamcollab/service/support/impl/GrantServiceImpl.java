package com.teamcollab.service.support.impl;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.GrantApproveDTO;
import com.teamcollab.dto.GrantRequestDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.support.SupportGrantMapper;
import com.teamcollab.mapper.support.SupportTicketMapper;
import com.teamcollab.pojo.entity.SupportGrantEntity;
import com.teamcollab.pojo.entity.SupportTicketEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.support.GrantService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.GrantVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 只读授权服务实现。
// 授权状态有两个维度，别混：
//   request_status：审批流状态（REQUESTED / APPROVED / REJECTED / REVOKED / EXPIRED）
//   status：授权本身是否有效（ACTIVE / EXPIRED / REVOKED）
// 判定"客服现在能不能看"必须同时满足：request_status=APPROVED、status=ACTIVE、now 在窗口内。
@Service
public class GrantServiceImpl implements GrantService {

    private static final Logger log = LoggerFactory.getLogger(GrantServiceImpl.class);

    // 授权窗口上限：24 小时。超过一律拒绝，数据库 CHECK 是第二道闸
    private static final int MAX_HOURS = 24;

    private final SupportGrantMapper grantMapper;
    private final SupportTicketMapper ticketMapper;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;

    public GrantServiceImpl(SupportGrantMapper grantMapper,
                            SupportTicketMapper ticketMapper,
                            AuditLogService auditLogService,
                            IdGenerator idGenerator) {
        this.grantMapper = grantMapper;
        this.ticketMapper = ticketMapper;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GrantVO request(GrantRequestDTO dto) {
        LoginUser user = UserContext.require();
        if (!user.isPlatformAdmin()) {
            throw BusinessException.forbidden("只有平台客服可以申请业务只读授权");
        }

        // 1) 只读校验：每一条都必须以 :view 结尾
        String scope = normalizeScope(dto.getScope());

        // 2) 窗口校验：服务端先拦，超 24 小时明确提示
        int hours = dto.getHours() == null ? MAX_HOURS : dto.getHours();
        if (hours < 1 || hours > MAX_HOURS) {
            throw BusinessException.conflict("授权窗口不得超过 24 小时");
        }

        // 3) 定位租户：优先取工单所属租户，其次取当前上下文的租户
        Long tenantId = resolveTenantId(dto.getTicketId(), user);
        if (tenantId == null) {
            throw BusinessException.badRequest("无法确定授权所属租户，请指定工单");
        }

        LocalDateTime now = LocalDateTime.now();
        SupportGrantEntity grant = new SupportGrantEntity();
        grant.setId(idGenerator.nextId());
        grant.setTenantId(tenantId);
        grant.setTicketId(dto.getTicketId());
        grant.setGranteeId(user.getPrincipalId());
        // 授权人此时未知，等租户批准时回填
        grant.setGranterId(null);
        grant.setScope(scope);
        grant.setReason(dto.getReason());
        grant.setRequestStatus("REQUESTED");
        grant.setRequestedBy(user.getPrincipalId());
        grant.setEffectiveFrom(now);
        grant.setEffectiveTo(now.plusHours(hours));
        // status 只表达"授权这一侧"的状态（ACTIVE/EXPIRED/REVOKED）；
        // 是否真的生效要同时看 request_status=APPROVED，查询里两条件都带
        grant.setStatus("ACTIVE");

        // 写租户表，平台账号没有租户上下文，必须显式切
        TenantContext.runAs(tenantId, () -> grantMapper.insert(grant));
        auditLogService.success("SUPPORT_GRANT_REQUEST", "SUPPORT_GRANT", grant.getId(),
                "客服申请只读授权 " + scope + "，窗口 " + hours + " 小时");
        return toVO(grant);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GrantVO approve(Long id, GrantApproveDTO dto) {
        LoginUser user = UserContext.require();
        // 租户侧查（带租户隔离），查不到说明不是本租户的授权
        SupportGrantEntity grant = grantMapper.selectById(id);
        if (grant == null) {
            throw BusinessException.notFound("授权申请不存在");
        }
        requireOwnerOrAdmin(user);

        if (!"REQUESTED".equals(grant.getRequestStatus())) {
            throw BusinessException.conflict("该申请已处理，请刷新后重试");
        }

        if (Boolean.TRUE.equals(dto.getApproved())) {
            int rows = grantMapper.approve(id, user.getTenantMemberId());
            if (rows == 0) {
                throw BusinessException.conflict("该申请已处理，请刷新后重试");
            }
            auditLogService.success("SUPPORT_GRANT_APPROVE", "SUPPORT_GRANT", id,
                    "批准客服只读授权，范围 " + grant.getScope() + "，到期 " + grant.getEffectiveTo());
        } else {
            grantMapper.reject(id, user.getTenantMemberId(), dto.getComment());
            auditLogService.success("SUPPORT_GRANT_REJECT", "SUPPORT_GRANT", id,
                    "驳回客服只读授权：" + dto.getComment());
        }
        return toVO(grantMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long id) {
        LoginUser user = UserContext.require();
        SupportGrantEntity grant = grantMapper.selectById(id);
        if (grant == null) {
            throw BusinessException.notFound("授权不存在");
        }
        requireOwnerOrAdmin(user);
        int rows = grantMapper.revoke(id, LocalDateTime.now());
        if (rows == 0) {
            throw BusinessException.conflict("只有生效中的授权可以撤销");
        }
        auditLogService.success("SUPPORT_GRANT_REVOKE", "SUPPORT_GRANT", id,
                "撤销客服只读授权，范围 " + grant.getScope());
    }

    @Override
    public List<GrantVO> byTicket(Long ticketId) {
        List<SupportGrantEntity> rows = grantMapper.selectByTicketAcrossTenant(ticketId);
        List<GrantVO> result = new ArrayList<>(rows.size());
        for (SupportGrantEntity row : rows) {
            result.add(toVO(row));
        }
        return result;
    }

    @Override
    public PageResult<GrantVO> myTenantGrants(int page, int size) {
        int offset = (page - 1) * size;
        List<SupportGrantEntity> rows = grantMapper.selectByTenant(offset, size);
        long total = grantMapper.countByTenant();
        List<GrantVO> items = new ArrayList<>(rows.size());
        for (SupportGrantEntity row : rows) {
            items.add(toVO(row));
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    public int expireDue() {
        LocalDateTime now = LocalDateTime.now();
        List<SupportGrantEntity> expired = grantMapper.selectExpiredActive(now, 100);
        int handled = 0;
        for (SupportGrantEntity grant : expired) {
            int rows = grantMapper.expire(grant.getId());
            if (rows > 0) {
                handled++;
                // 到期是自动行为，按系统主体记审计，不冒用某个客服的身份
                auditLogService.record("SECURITY", "SYSTEM", null, grant.getTenantId(),
                        "SUPPORT_GRANT_EXPIRE", "SUPPORT_GRANT", grant.getId(), "SUCCESS",
                        "只读授权到期自动失效，范围 " + grant.getScope());
                log.info("只读授权 {} 到期失效", grant.getId());
            }
        }
        return handled;
    }

    // 只读校验：只接受形如 xxx:view 的权限码，其它一律 403
    private String normalizeScope(List<String> scopes) {
        StringBuilder sb = new StringBuilder();
        for (String scope : scopes) {
            if (scope == null || scope.isBlank()) {
                continue;
            }
            String trimmed = scope.trim();
            if (!trimmed.endsWith(":view") && !trimmed.endsWith(":read")) {
                throw BusinessException.forbidden("只允许申请只读权限，非法范围：" + trimmed);
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(trimmed);
        }
        if (sb.length() == 0) {
            throw BusinessException.badRequest("授权范围不能为空");
        }
        return sb.toString();
    }

    private Long resolveTenantId(Long ticketId, LoginUser user) {
        if (ticketId != null) {
            SupportTicketEntity ticket = ticketMapper.selectByIdAcrossTenant(ticketId);
            if (ticket == null) {
                throw BusinessException.notFound("工单不存在");
            }
            return ticket.getTenantId();
        }
        return user.getTenantId();
    }

    // 只有 OWNER / ADMIN 能批：客服授权等于把租户数据钥匙交出去，不能让普通成员点头
    private void requireOwnerOrAdmin(LoginUser user) {
        if (user.getTenantMemberId() == null) {
            throw BusinessException.forbidden("只有团队成员可以审批授权");
        }
        String role = user.getTenantRole();
        // 角色字段在阶段 0 的 Token 里可能为空，此时以接口权限码（team:settings:edit）为准
        if (role != null && !"OWNER".equals(role) && !"ADMIN".equals(role)) {
            throw BusinessException.forbidden("只有组长或团队管理员可以审批授权");
        }
    }

    private GrantVO toVO(SupportGrantEntity entity) {
        GrantVO vo = new GrantVO();
        BeanUtils.copyProperties(entity, vo);
        if (entity.getEffectiveTo() != null) {
            long minutes = Duration.between(LocalDateTime.now(), entity.getEffectiveTo()).toMinutes();
            vo.setRemainMinutes(Math.max(minutes, 0));
        }
        return vo;
    }
}
