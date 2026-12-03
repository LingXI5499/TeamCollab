package com.teamcollab.service.platform.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.PlatformApplyCreateDTO;
import com.teamcollab.dto.PlatformTenantCreateDTO;
import com.teamcollab.dto.PlatformTenantUpdateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.platform.PlatformOperationsMapper;
import com.teamcollab.mapper.tenant.TenantInviteMapper;
import com.teamcollab.mapper.tenant.TenantMapper;
import com.teamcollab.pojo.entity.TenantEntity;
import com.teamcollab.pojo.entity.TenantInviteEntity;
import com.teamcollab.pojo.vo.PlatformDashboardVO;
import com.teamcollab.pojo.vo.PlatformTenantApplyVO;
import com.teamcollab.pojo.vo.PlatformTenantVO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.platform.PlatformOperationsService;
import com.teamcollab.utils.IdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

// 平台运营实现：查询跨租户元数据，客服代建只开租户壳，不代替团队初始化
@Service
public class PlatformOperationsServiceImpl implements PlatformOperationsService {

    private final PlatformOperationsMapper mapper;
    private final TenantMapper tenantMapper;
    private final TenantInviteMapper inviteMapper;
    private final IdGenerator idGenerator;

    public PlatformOperationsServiceImpl(PlatformOperationsMapper mapper, TenantMapper tenantMapper,
                                         TenantInviteMapper inviteMapper, IdGenerator idGenerator) {
        this.mapper = mapper;
        this.tenantMapper = tenantMapper;
        this.inviteMapper = inviteMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public PlatformDashboardVO dashboard() {
        PlatformDashboardVO dashboard = mapper.selectDashboard();
        if (dashboard == null) {
            dashboard = new PlatformDashboardVO();
        }
        // SQL 的 SUM 在空表时可能返回 null，统一兜底为 0，前端不出现空白 KPI
        dashboard.setTenantTotal(zero(dashboard.getTenantTotal()));
        dashboard.setActiveTenants(zero(dashboard.getActiveTenants()));
        dashboard.setTrialTenants(zero(dashboard.getTrialTenants()));
        dashboard.setPendingTenants(zero(dashboard.getPendingTenants()));
        dashboard.setPaidTenants(zero(dashboard.getPaidTenants()));
        dashboard.setSeatUsed(zero(dashboard.getSeatUsed()));
        dashboard.setSeatLimit(zero(dashboard.getSeatLimit()));
        dashboard.setPendingOrders(zero(dashboard.getPendingOrders()));
        dashboard.setPendingRefunds(zero(dashboard.getPendingRefunds()));
        dashboard.setPaidOrders(zero(dashboard.getPaidOrders()));
        dashboard.setPlanDistribution(mapper.selectPlanDistribution());
        dashboard.setLifecycle(mapper.selectLifecycleDistribution());
        dashboard.setRecentTenants(mapper.selectRecentTenants(5));
        return dashboard;
    }

    @Override
    public PageResult<PlatformTenantVO> tenants(String keyword, String status, String planCode, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        String normalizedKeyword = trimToNull(keyword);
        String normalizedStatus = trimToNull(status);
        String normalizedPlan = trimToNull(planCode);
        long total = mapper.countTenants(normalizedKeyword, normalizedStatus, normalizedPlan);
        return PageResult.of(safePage, safeSize, total,
                mapper.selectTenants(normalizedKeyword, normalizedStatus, normalizedPlan,
                        (safePage - 1) * safeSize, safeSize));
    }

    @Override
    public PlatformTenantVO tenantDetail(Long id) {
        PlatformTenantVO tenant = mapper.selectTenantById(id);
        if (tenant == null) {
            throw BusinessException.notFound("租户不存在");
        }
        return tenant;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTenantVO createTenant(PlatformTenantCreateDTO request) {
        return createTenantShell(request.getTenantName(), request.getIndustry(),
                "TEAM", 20, request.getOwnerName(), request.getOwnerEmail());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTenantVO updateTenant(Long id, PlatformTenantUpdateDTO request) {
        TenantEntity tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw BusinessException.notFound("租户不存在");
        }
        tenant.setTenantName(request.getTenantName().trim());
        tenant.setIndustry(trimToNull(request.getIndustry()));
        tenant.setOwnerName(request.getOwnerName().trim());
        tenant.setOwnerEmail(trimToNull(request.getOwnerEmail()));
        tenant.setUpdateTime(LocalDateTime.now());
        tenantMapper.updateById(tenant);
        return mapper.selectTenantById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTenantVO updateTenantStatus(Long id, String status) {
        TenantEntity tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw BusinessException.notFound("租户不存在");
        }
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(normalized) && !"SUSPENDED".equals(normalized)) {
            throw BusinessException.badRequest("租户状态只支持 ACTIVE / SUSPENDED");
        }
        tenant.setStatus(normalized);
        tenant.setLifecycleStage("ACTIVE".equals(normalized) ? "ACTIVE" : "SUSPENDED");
        tenant.setUpdateTime(LocalDateTime.now());
        tenantMapper.updateById(tenant);
        return mapper.selectTenantById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTenantVO approveApply(Long id) {
        PlatformTenantApplyVO apply = mapper.selectApplyById(id);
        if (apply == null) {
            throw BusinessException.notFound("申请不存在");
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw BusinessException.conflict("申请已处理，不能重复审批");
        }
        PlatformTenantVO tenant = createTenantShell(apply.getTeamName(), apply.getIndustry(),
                "TEAM", 20, apply.getOwnerName(), apply.getOwnerEmail());
        Long reviewerId = UserContext.get() == null ? null : UserContext.get().getPrincipalId();
        int updated = mapper.updateApplyStatus(id, "APPROVED", tenant.getId(), reviewerId, null);
        if (updated == 0) {
            throw BusinessException.conflict("申请状态已变化，请刷新后重试");
        }
        return tenant;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectApply(Long id, String reason) {
        PlatformTenantApplyVO apply = mapper.selectApplyById(id);
        if (apply == null) {
            throw BusinessException.notFound("申请不存在");
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw BusinessException.conflict("申请已处理，不能重复审批");
        }
        Long reviewerId = UserContext.get() == null ? null : UserContext.get().getPrincipalId();
        int updated = mapper.updateApplyStatus(id, "REJECTED", apply.getTenantId(), reviewerId, reason);
        if (updated == 0) {
            throw BusinessException.conflict("申请状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformTenantApplyVO createApply(PlatformApplyCreateDTO request) {
        String planCode = request.getPlanCode().trim().toUpperCase(Locale.ROOT);
        Integer planSeatLimit = mapper.selectPlanSeatLimit(planCode);
        if (planSeatLimit == null) {
            throw BusinessException.badRequest("套餐不存在或已下架：" + planCode);
        }
        if (request.getSeatCount() > planSeatLimit) {
            throw BusinessException.badRequest("申请席位超过套餐上限：" + planSeatLimit);
        }
        Long id = idGenerator.nextId();
        String applyNo = "APP-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"));
        // 平台代录 / 模拟申请没有真实申请人，applicant_id 留空，避免与 reviewer 相同触发 chk_tenant_apply_sep
        mapper.insertApply(id, applyNo, request.getTeamName().trim(), trimToNull(request.getIndustry()),
                request.getOwnerName().trim(), request.getOwnerEmail().trim(), planCode,
                request.getSeatCount(), "SELF", "PENDING", null);
        return mapper.selectApplyById(id);
    }

    // 客服代建与申请审批共用：只开租户壳，角色/成员/首项目由团队所有者激活后初始化
    private PlatformTenantVO createTenantShell(String tenantName, String industry, String planCode,
                                               Integer seatLimit, String ownerName, String ownerEmail) {
        String normalizedPlan = planCode.trim().toUpperCase(Locale.ROOT);
        Integer planSeatLimit = mapper.selectPlanSeatLimit(normalizedPlan);
        if (planSeatLimit == null) {
            throw BusinessException.badRequest("套餐不存在或已下架：" + normalizedPlan);
        }
        if (seatLimit > planSeatLimit) {
            throw BusinessException.badRequest("席位数超过套餐上限：" + planSeatLimit);
        }

        LocalDateTime now = LocalDateTime.now();
        TenantEntity entity = new TenantEntity();
        entity.setId(idGenerator.nextId());
        entity.setTenantCode("TENANT-" + now.format(DateTimeFormatter.ofPattern("yyMMddHHmmss")));
        entity.setTenantName(tenantName.trim());
        entity.setIndustry(trimToNull(industry));
        entity.setPlanCode(normalizedPlan);
        entity.setSeatLimit(seatLimit);
        entity.setSeatUsed(0);
        entity.setOwnerName(ownerName.trim());
        entity.setOwnerEmail(trimToNull(ownerEmail));
        entity.setStatus("PENDING");
        entity.setBillingStatus("TRIAL");
        entity.setLifecycleStage("PROVISIONED");
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setIsDeleted(0);
        mapper.insertTenant(entity);

        // 开通即生成 BOSS 激活邀请：BOSS 注册/登录后接受，才能成为团队 OWNER
        if (ownerEmail != null && !ownerEmail.isBlank()) {
            TenantInviteEntity invite = new TenantInviteEntity();
            invite.setTenantId(entity.getId());
            invite.setEmail(ownerEmail.trim());
            invite.setUserName(ownerName.trim());
            invite.setTeamRole("OWNER");
            invite.setInviteCode("iv_" + UUID.randomUUID().toString().replace("-", ""));
            // tenant_invite.inviter_id 非空；平台代建时记录当前平台操作人，兜底内置超管
            Long inviterId = UserContext.get() == null ? null : UserContext.get().getPrincipalId();
            invite.setInviterId(inviterId == null ? 1L : inviterId);
            invite.setSource("PLATFORM");
            invite.setStatus("PENDING");
            invite.setExpireTime(now.plusDays(7));
            invite.setCreateTime(now);
            invite.setUpdateTime(now);
            inviteMapper.insert(invite);
        }

        return mapper.selectTenantById(entity.getId());
    }

    @Override
    public PageResult<PlatformTenantApplyVO> applies(String status, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        String normalizedStatus = trimToNull(status);
        long total = mapper.countApplies(normalizedStatus);
        return PageResult.of(safePage, safeSize, total,
                mapper.selectApplies(normalizedStatus, (safePage - 1) * safeSize, safeSize));
    }

    private static int zero(Integer value) {
        return value == null ? 0 : value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
