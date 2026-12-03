package com.teamcollab.service.billing.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.PackagePlanMapper;
import com.teamcollab.mapper.billing.TenantSubscriptionMapper;
import com.teamcollab.mapper.tenant.TenantMapper;
import com.teamcollab.pojo.entity.PackagePlanEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.pojo.entity.TenantEntity;
import com.teamcollab.pojo.entity.TenantSubscriptionEntity;
import com.teamcollab.service.billing.SubscriptionService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.SubscriptionVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

// 订阅权益服务实现。
// append-only：任何权益变化都是"新增一条快照 + 把旧快照置 SUPERSEDED"，
// 不 UPDATE 覆盖。这样退款、续费、降级都能回溯，也能解释"当时为什么有这个权益"。
@Service
public class SubscriptionServiceImpl implements SubscriptionService {

    private final TenantSubscriptionMapper subscriptionMapper;
    private final PackagePlanMapper planMapper;
    private final TenantMapper tenantMapper;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public SubscriptionServiceImpl(TenantSubscriptionMapper subscriptionMapper,
                                   PackagePlanMapper planMapper,
                                   TenantMapper tenantMapper,
                                   IdGenerator idGenerator,
                                   ObjectMapper objectMapper) {
        this.subscriptionMapper = subscriptionMapper;
        this.planMapper = planMapper;
        this.tenantMapper = tenantMapper;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    @Override
    public SubscriptionVO current(Long tenantId) {
        // 注意：本方法依赖 TenantContext 注入租户条件，调用前必须已设置上下文。
        // 续费单可能提前支付、服务期在未来，当前套餐必须取“覆盖今天”的一期。
        TenantSubscriptionEntity entity = subscriptionMapper.selectCurrentActive(tenantId);
        if (entity == null) {
            return null;
        }
        SubscriptionVO vo = new SubscriptionVO();
        BeanUtils.copyProperties(entity, vo);
        // 距到期天数：负数表示已过期，前端据此显示续费提醒
        if (entity.getPeriodEnd() != null) {
            vo.setDaysToExpire(ChronoUnit.DAYS.between(LocalDate.now(), entity.getPeriodEnd()));
        }
        return vo;
    }

    @Override
    public LocalDate paidThrough(Long tenantId) {
        TenantSubscriptionEntity entity = subscriptionMapper.selectLatestActive(tenantId);
        return entity == null ? null : entity.getPeriodEnd();
    }

    @Override
    public java.util.List<SubscriptionVO> history(Long tenantId, int limit) {
        java.util.List<TenantSubscriptionEntity> rows = subscriptionMapper.selectHistory(tenantId, limit);
        java.util.List<SubscriptionVO> result = new java.util.ArrayList<>(rows.size());
        for (TenantSubscriptionEntity row : rows) {
            SubscriptionVO vo = new SubscriptionVO();
            BeanUtils.copyProperties(row, vo);
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grantForOrder(SubscriptionOrderEntity order) {
        // 按订单快照里的 plan_version 取权益，不用"当前最新版本"——
        // 客户三个月前买的旧版本，履约要按旧版本的配额
        PackagePlanEntity plan = planMapper.selectByCodeAndVersion(
                order.getPlanCode(), order.getPlanVersion() == null ? 1 : order.getPlanVersion());
        if (plan == null) {
            throw new BusinessException("订单引用的套餐版本不存在，无法授予权益");
        }

        TenantSubscriptionEntity previous = subscriptionMapper.selectLatestActive(order.getTenantId());
        Integer maxSeq = subscriptionMapper.selectMaxSeq(order.getTenantId());
        int seq = (maxSeq == null ? 0 : maxSeq) + 1;

        TenantSubscriptionEntity snapshot = new TenantSubscriptionEntity();
        snapshot.setId(idGenerator.nextId());
        snapshot.setTenantId(order.getTenantId());
        snapshot.setSeq(seq);
        snapshot.setPlanCode(order.getPlanCode());
        snapshot.setPlanVersion(order.getPlanVersion());
        snapshot.setSeatLimit(plan.getSeatLimit());
        snapshot.setProjectLimit(plan.getProjectLimit());
        snapshot.setFeatureJson(buildFeatureSnapshot(plan));
        snapshot.setPeriodStart(order.getPeriodStart() == null ? LocalDate.now() : order.getPeriodStart());
        snapshot.setPeriodEnd(order.getPeriodEnd() == null ? LocalDate.now().plusMonths(1) : order.getPeriodEnd());
        snapshot.setStatus("ACTIVE");
        snapshot.setSourceOrderNo(order.getOrderNo());

        if (previous != null) {
            snapshot.setPrevId(previous.getId());
            // 未来生效的续费不与本期互斥：本期继续 ACTIVE，到期后自动切到新一期。
            // 只有新一期从今天或更早开始，才把上一期置为 SUPERSEDED。
            if (!snapshot.getPeriodStart().isAfter(LocalDate.now())) {
                subscriptionMapper.supersede(previous.getId());
            }
        }
        subscriptionMapper.insert(snapshot);

        // 支付成功后同步租户侧快照：租户状态、套餐和续费日必须与权益一致
        TenantEntity tenant = tenantMapper.selectById(order.getTenantId());
        if (tenant != null) {
            tenant.setPlanCode(order.getPlanCode());
            tenant.setSeatLimit(plan.getSeatLimit());
            tenant.setStatus("ACTIVE");
            tenant.setBillingStatus("ACTIVE");
            tenant.setLifecycleStage("ACTIVE");
            tenant.setRenewDate(snapshot.getPeriodEnd());
            tenant.setActivatedAt(tenant.getActivatedAt() == null ? java.time.LocalDateTime.now() : tenant.getActivatedAt());
            tenant.setUpdateTime(java.time.LocalDateTime.now());
            tenantMapper.updateById(tenant);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revokeForRefund(String orderNo, Long tenantId) {
        TenantSubscriptionEntity current = subscriptionMapper.selectLatestActive(tenantId);
        if (current == null) {
            // 没有生效权益（例如权益已过期后才退款），无需回收，但退款照常进行
            return;
        }
        // 只回收"这笔订单授予的"快照：如果客户退款后又续了费，
        // 当前快照来自新订单，不能被这笔退款误伤
        if (!orderNo.equals(current.getSourceOrderNo())) {
            return;
        }
        subscriptionMapper.revoke(current.getId());

        // 恢复上一份仍在有效期内的快照：退掉续费单后，原来的服务期应该还在
        if (current.getPrevId() == null) {
            return;
        }
        TenantSubscriptionEntity previous = subscriptionMapper.selectById(current.getPrevId());
        if (previous == null || previous.getPeriodEnd() == null) {
            return;
        }
        if (previous.getPeriodEnd().isBefore(LocalDate.now())) {
            // 上一份也已过期，不恢复，避免造出一份"已过期却 ACTIVE"的假权益
            return;
        }
        Integer maxSeq = subscriptionMapper.selectMaxSeq(tenantId);
        TenantSubscriptionEntity restored = new TenantSubscriptionEntity();
        BeanUtils.copyProperties(previous, restored);
        restored.setId(idGenerator.nextId());
        restored.setSeq((maxSeq == null ? 0 : maxSeq) + 1);
        restored.setPrevId(current.getId());
        restored.setStatus("ACTIVE");
        subscriptionMapper.insert(restored);
    }

    // 权益快照：把套餐上的配额摊平存下来，消费方不必再关联 package_plan
    private String buildFeatureSnapshot(PackagePlanEntity plan) {
        Map<String, Object> feature = new LinkedHashMap<>();
        feature.put("storageGb", plan.getStorageGb());
        feature.put("apiLimit", plan.getApiLimit());
        feature.put("auditDays", plan.getAuditDays());
        feature.put("customRoleLimit", plan.getCustomRoleLimit());
        feature.put("trialDays", plan.getTrialDays());
        // 套餐上自定义的功能开关原样带上，不做解析，避免这里成为第二个真相
        if (plan.getFeatureJson() != null && !plan.getFeatureJson().isBlank()) {
            feature.put("extra", plan.getFeatureJson());
        }
        try {
            return objectMapper.writeValueAsString(feature);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("权益快照序列化失败", e);
        }
    }
}
