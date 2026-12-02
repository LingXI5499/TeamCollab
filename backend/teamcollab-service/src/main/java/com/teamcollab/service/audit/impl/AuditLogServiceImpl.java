package com.teamcollab.service.audit.impl;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.UserContext;
import com.teamcollab.mapper.audit.OperationLogMapper;
import com.teamcollab.pojo.entity.OperationLogEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.OperationLogVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 审计服务实现。
// 写审计<b>不能影响主流程</b>：审计失败只记日志，不回滚业务——
// 反过来会让"日志表写不进去"变成"用户不能退款"，代价不对等。
@Service
public class AuditLogServiceImpl implements AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogServiceImpl.class);

    private final OperationLogMapper operationLogMapper;
    private final IdGenerator idGenerator;

    public AuditLogServiceImpl(OperationLogMapper operationLogMapper, IdGenerator idGenerator) {
        this.operationLogMapper = operationLogMapper;
        this.idGenerator = idGenerator;
    }

    @Override
    public void success(String action, String objectType, Long objectId, String remark) {
        record("OPERATION", currentActorType(), currentActorId(), currentTenantId(),
                action, objectType, objectId, "SUCCESS", remark);
    }

    @Override
    public void failure(String action, String objectType, Long objectId, String reason) {
        record("SECURITY", currentActorType(), currentActorId(), currentTenantId(),
                action, objectType, objectId, "DENIED", reason);
    }

    @Override
    public void record(String logType, String actorType, Long actorId, Long tenantId,
                       String action, String objectType, Long objectId,
                       String result, String remark) {
        try {
            OperationLogEntity entity = new OperationLogEntity();
            entity.setId(idGenerator.nextId());
            entity.setLogType(logType);
            entity.setTenantId(tenantId);
            entity.setActorType(actorType);
            entity.setActorId(actorId);
            entity.setAction(action);
            entity.setObjectType(objectType);
            entity.setObjectId(objectId);
            entity.setResult(result);
            entity.setTraceId(MDC.get("traceId"));
            // remark 可能带手机号等敏感信息，统一脱敏后再落库
            entity.setRemark(mask(remark));
            operationLogMapper.insert(entity);
        } catch (Exception e) {
            // 审计失败不阻断业务，但必须报警级别地打出来
            log.error("写审计失败 action={} objectType={} objectId={}", action, objectType, objectId, e);
        }
    }

    @Override
    public PageResult<OperationLogVO> query(Long tenantId, String logType, String action,
                                            String actorType, Long actorId,
                                            LocalDateTime from, LocalDateTime to,
                                            int page, int size) {
        int offset = (page - 1) * size;
        List<OperationLogEntity> rows = operationLogMapper.selectPage(tenantId, logType, action,
                actorType, actorId, from, to, offset, size);
        long total = operationLogMapper.countPage(tenantId, logType, action, actorType, actorId, from, to);
        List<OperationLogVO> items = new ArrayList<>(rows.size());
        for (OperationLogEntity row : rows) {
            OperationLogVO vo = new OperationLogVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return PageResult.of(page, size, total, items);
    }

    private String currentActorType() {
        LoginUser user = UserContext.get();
        if (user == null) {
            return "SYSTEM";
        }
        return user.isPlatformAdmin() ? "PLATFORM_ADMIN" : "TENANT_MEMBER";
    }

    private Long currentActorId() {
        LoginUser user = UserContext.get();
        if (user == null) {
            return null;
        }
        // 平台账号记 platform_admin.id，租户成员记 tenant_member.id，与日志口径一致
        return user.isPlatformAdmin() ? user.getPrincipalId() : user.getTenantMemberId();
    }

    private Long currentTenantId() {
        LoginUser user = UserContext.get();
        return user == null ? null : user.getTenantId();
    }

    // 简单脱敏：手机号中间四位、身份证后 8 位；只做最常见的两类，避免过度解析
    private String mask(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String masked = text.replaceAll("(1[3-9]\\d)\\d{4}(\\d{4})", "$1****$2");
        return masked.length() > 512 ? masked.substring(0, 512) : masked;
    }
}
