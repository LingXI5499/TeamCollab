package com.teamcollab.service.tenant.impl;

import com.teamcollab.constant.AuthConstant;
import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.rbac.OperationLogMapper;
import com.teamcollab.mapper.tenant.TenantOffboardingMapper;
import com.teamcollab.pojo.dto.OffboardingApplyRequest;
import com.teamcollab.pojo.dto.OffboardingReviewRequest;
import com.teamcollab.pojo.entity.OperationLogEntity;
import com.teamcollab.pojo.entity.TenantMemberEntity;
import com.teamcollab.pojo.entity.TenantOffboardingEntity;
import com.teamcollab.pojo.vo.DataPackageVO;
import com.teamcollab.pojo.vo.OffboardingVO;
import com.teamcollab.service.tenant.TenantOffboardingService;
import com.teamcollab.utils.IdGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// 租户注销实现：审批人与申请人分离，状态机严格逐级推进
@Service
public class TenantOffboardingServiceImpl implements TenantOffboardingService {

    private static final String STATUS_APPLIED = "APPLIED";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_PACKING = "PACKING";
    private static final String STATUS_READY = "READY";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final TenantOffboardingMapper offboardingMapper;
    private final OperationLogMapper operationLogMapper;
    private final IdGenerator idGenerator;

    // 对象存储公网前缀；没接存储时留空走默认演示地址
    @Value("${teamcollab.storage.public-base:https://files.teamcollab.local}")
    private String storageBase;

    public TenantOffboardingServiceImpl(TenantOffboardingMapper offboardingMapper,
                                        OperationLogMapper operationLogMapper,
                                        IdGenerator idGenerator) {
        this.offboardingMapper = offboardingMapper;
        this.operationLogMapper = operationLogMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OffboardingVO apply(Long teamId, OffboardingApplyRequest request) {
        validateTeamContext(teamId);
        LoginUser user = UserContext.require();
        if (!AuthConstant.PRINCIPAL_TENANT.equals(user.getPrincipalType())) {
            throw BusinessException.forbidden("平台账号不能发起租户注销");
        }
        TenantMemberEntity member = offboardingMapper.selectMemberByUser(teamId, user.getPrincipalId());
        if (member == null || !AuthConstant.ROLE_OWNER.equals(member.getTeamRole())) {
            throw BusinessException.forbidden("仅团队 OWNER 可以发起注销");
        }
        if (offboardingMapper.selectActiveByTenant(teamId) != null) {
            throw BusinessException.conflict("已有进行中的注销申请，不能重复提交");
        }

        LocalDateTime now = LocalDateTime.now();
        long id = idGenerator.nextId();
        TenantOffboardingEntity entity = new TenantOffboardingEntity();
        entity.setId(id);
        entity.setTenantId(teamId);
        entity.setRequestNo("OFF-" + now.format(NO_DATE) + "-" + String.valueOf(id).substring(String.valueOf(id).length() - 6));
        entity.setReason(request.getReason().trim());
        entity.setApplicantId(member.getId());
        entity.setStatus(STATUS_APPLIED);
        entity.setPackageSize(0L);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        offboardingMapper.insertOffboarding(entity);

        writeLog("OFFBOARD_APPLY", "TENANT_OFFBOARDING", id, teamId, "发起租户注销");
        return toVO(entity);
    }

    @Override
    public List<OffboardingVO> list(Long teamId) {
        validateTeamContext(teamId);
        List<OffboardingVO> result = new ArrayList<>();
        for (TenantOffboardingEntity entity : offboardingMapper.selectByTenant(teamId)) {
            result.add(toVO(entity));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OffboardingVO review(Long teamId, Long id, OffboardingReviewRequest request) {
        validateTeamContext(teamId);
        LoginUser user = UserContext.require();
        if (!AuthConstant.PRINCIPAL_PLATFORM.equals(user.getPrincipalType())) {
            throw BusinessException.forbidden("仅平台账号可以审批注销");
        }

        TenantOffboardingEntity entity = requireEntity(teamId, id);
        String action = request.getAction();
        LocalDateTime now = LocalDateTime.now();
        switch (action) {
            case "APPROVE" -> {
                requireStatus(entity, STATUS_APPLIED);
                entity.setStatus(STATUS_APPROVED);
                entity.setApproverId(user.getPrincipalId());
            }
            case "REJECT" -> {
                requireStatus(entity, STATUS_APPLIED);
                if (request.getRejectReason() == null || request.getRejectReason().isBlank()) {
                    throw BusinessException.badRequest("驳回必须填写驳回原因");
                }
                entity.setStatus(STATUS_REJECTED);
                entity.setApproverId(user.getPrincipalId());
                entity.setRejectReason(request.getRejectReason().trim());
            }
            case "PACK" -> {
                requireStatus(entity, STATUS_APPROVED);
                entity.setStatus(STATUS_PACKING);
            }
            case "READY" -> {
                requireStatus(entity, STATUS_PACKING);
                if (request.getDataPackageKey() == null || request.getDataPackageKey().isBlank()) {
                    throw BusinessException.badRequest("数据包就绪必须提供 dataPackageKey");
                }
                entity.setStatus(STATUS_READY);
                entity.setDataPackageKey(request.getDataPackageKey().trim());
                entity.setPackageSize(request.getPackageSize() == null ? 0L : request.getPackageSize());
                // 下载链接 7 天过期，物理删除留 30 天窗口
                entity.setPackageExpireAt(now.plusDays(7));
                entity.setScheduledDeleteAt(now.plusDays(30));
            }
            case "COMPLETE" -> {
                requireStatus(entity, STATUS_READY);
                entity.setStatus(STATUS_COMPLETED);
                entity.setCompletedAt(now);
            }
            default -> throw BusinessException.badRequest("不支持的操作类型");
        }
        entity.setUpdateTime(now);
        offboardingMapper.updateOffboarding(entity);

        writeLog("OFFBOARD_" + action, "TENANT_OFFBOARDING", entity.getId(), teamId,
                "注销单状态推进为 " + entity.getStatus());
        return toVO(entity);
    }

    @Override
    public DataPackageVO dataPackage(Long teamId, Long id) {
        validateTeamContext(teamId);
        TenantOffboardingEntity entity = requireEntity(teamId, id);
        if (!STATUS_READY.equals(entity.getStatus()) && !STATUS_COMPLETED.equals(entity.getStatus())) {
            throw BusinessException.conflict("数据包尚未就绪");
        }
        if (entity.getDataPackageKey() == null || entity.getDataPackageKey().isBlank()) {
            throw BusinessException.conflict("数据包尚未生成");
        }
        if (entity.getPackageExpireAt() != null && entity.getPackageExpireAt().isBefore(LocalDateTime.now())) {
            throw BusinessException.conflict("数据包已过期，请重新发起导出");
        }

        String base = storageBase.endsWith("/") ? storageBase.substring(0, storageBase.length() - 1) : storageBase;
        String key = entity.getDataPackageKey().startsWith("/")
                ? entity.getDataPackageKey().substring(1) : entity.getDataPackageKey();
        DataPackageVO vo = new DataPackageVO();
        vo.setDownloadUrl(base + "/" + key);
        vo.setExpireAt(entity.getPackageExpireAt());
        writeLog("OFFBOARD_DOWNLOAD", "TENANT_OFFBOARDING", entity.getId(), teamId, "获取数据包下载凭证");
        return vo;
    }

    // 路径里的 teamId 必须与当前请求的租户上下文一致，防跨租户
    private void validateTeamContext(Long teamId) {
        if (teamId == null) {
            throw BusinessException.badRequest("团队 ID 不能为空");
        }
        Long contextTenantId = TenantContext.get();
        if (contextTenantId == null || !contextTenantId.equals(teamId)) {
            throw BusinessException.forbidden("无权限");
        }
    }

    private TenantOffboardingEntity requireEntity(Long teamId, Long id) {
        TenantOffboardingEntity entity = offboardingMapper.selectByIdAndTenant(id, teamId);
        if (entity == null) {
            throw BusinessException.notFound("注销单不存在");
        }
        return entity;
    }

    private void requireStatus(TenantOffboardingEntity entity, String expected) {
        if (!expected.equals(entity.getStatus())) {
            throw BusinessException.conflict("注销单当前状态为 " + entity.getStatus() + "，不允许该操作");
        }
    }

    private void writeLog(String action, String objectType, Long objectId, Long tenantId, String remark) {
        LoginUser user = UserContext.get();
        OperationLogEntity log = new OperationLogEntity();
        log.setId(idGenerator.nextId());
        log.setLogType("AUDIT");
        log.setTenantId(tenantId);
        log.setActorType(user == null ? "SYSTEM" : user.getPrincipalType());
        log.setActorId(user == null ? null : user.getPrincipalId());
        log.setAction(action);
        log.setObjectType(objectType);
        log.setObjectId(objectId);
        log.setResult("SUCCESS");
        log.setRemark(remark);
        log.setCreateTime(LocalDateTime.now());
        operationLogMapper.insertLog(log);
    }

    private OffboardingVO toVO(TenantOffboardingEntity entity) {
        OffboardingVO vo = new OffboardingVO();
        vo.setId(entity.getId());
        vo.setTenantId(entity.getTenantId());
        vo.setRequestNo(entity.getRequestNo());
        vo.setReason(entity.getReason());
        vo.setApplicantId(entity.getApplicantId());
        vo.setApproverId(entity.getApproverId());
        vo.setStatus(entity.getStatus());
        vo.setPackageSize(entity.getPackageSize());
        vo.setPackageExpireAt(entity.getPackageExpireAt());
        vo.setScheduledDeleteAt(entity.getScheduledDeleteAt());
        vo.setRejectReason(entity.getRejectReason());
        vo.setCompletedAt(entity.getCompletedAt());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
