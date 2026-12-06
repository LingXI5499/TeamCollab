package com.teamcollab.service.billing.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamcollab.context.TenantContext;
import com.teamcollab.dto.DunningPatchDTO;
import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.billing.DunningTaskMapper;
import com.teamcollab.mapper.billing.TenantSuspendMapper;
import com.teamcollab.pojo.entity.DunningTaskEntity;
import com.teamcollab.pojo.entity.SubscriptionOrderEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.billing.BillingConstants;
import com.teamcollab.service.billing.DunningService;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.DunningTaskVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 催收服务实现。
// 为什么用定时扫表而不是延迟队列：运营要能"这次先别催"，延迟队列里的消息改不了。
// 代价是精度只到分钟，对催收场景完全够。
@Service
public class DunningServiceImpl implements DunningService {

    private static final Logger log = LoggerFactory.getLogger(DunningServiceImpl.class);

    // 每条催收消息最多尝试 3 次，仍失败则置 SKIPPED 并记原因
    private static final int MAX_SEND_ATTEMPTS = 3;

    // 每天 09:00 发提醒，客户白天能看到
    private static final int REMIND_HOUR = 9;

    private final DunningTaskMapper dunningTaskMapper;
    private final TenantSuspendMapper tenantSuspendMapper;
    private final OutboxService outboxService;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;
    private final ObjectMapper objectMapper;

    public DunningServiceImpl(DunningTaskMapper dunningTaskMapper,
                              TenantSuspendMapper tenantSuspendMapper,
                              OutboxService outboxService,
                              AuditLogService auditLogService,
                              IdGenerator idGenerator,
                              ObjectMapper objectMapper) {
        this.dunningTaskMapper = dunningTaskMapper;
        this.tenantSuspendMapper = tenantSuspendMapper;
        this.outboxService = outboxService;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
        this.objectMapper = objectMapper;
    }

    @Override
    public PageResult<DunningTaskVO> list(Long tenantId, String status, String stage, int page, int size) {
        int offset = (page - 1) * size;
        List<DunningTaskEntity> rows = dunningTaskMapper.selectPlatformPage(tenantId, status, stage, offset, size);
        long total = dunningTaskMapper.countPlatformPage(tenantId, status, stage);
        List<DunningTaskVO> items = new ArrayList<>(rows.size());
        for (DunningTaskEntity row : rows) {
            DunningTaskVO vo = new DunningTaskVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remind(Long id) {
        DunningTaskEntity task = dunningTaskMapper.selectById(id);
        if (task == null) {
            throw BusinessException.notFound("催收任务不存在");
        }
        if (BillingConstants.DUNNING_DONE.equals(task.getStatus())) {
            throw BusinessException.conflict("该订单已完成支付，催收任务已结束");
        }
        // dunning_task 有 tenant_id，平台账号没有租户上下文，必须先切到任务所属租户
        TenantContext.runAs(task.getTenantId(), () -> {
            // 手工催收同样要抢占，避免与定时任务同时发两条
            if (dunningTaskMapper.claim(id) == 0) {
                throw BusinessException.conflict("任务正在执行中，请稍后刷新");
            }
            send(task);
            dunningTaskMapper.markSent(id, nvl(task.getRemindCount()) + 1);
        });
        auditLogService.success("DUNNING_REMIND", "DUNNING", id,
                "手工催收订单 " + task.getOrderNo() + " 阶段 " + task.getStage());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void patch(Long id, DunningPatchDTO dto) {
        DunningTaskEntity task = dunningTaskMapper.selectById(id);
        if (task == null) {
            throw BusinessException.notFound("催收任务不存在");
        }
        if (BillingConstants.DUNNING_SKIPPED.equals(dto.getStatus())) {
            final int[] rows = {0};
            TenantContext.runAs(task.getTenantId(), () ->
                    rows[0] = dunningTaskMapper.markSkipped(id, dto.getNote()));
            if (rows[0] == 0) {
                throw BusinessException.conflict("任务状态已变更，请刷新后重试");
            }
            auditLogService.success("DUNNING_SKIP", "DUNNING", id,
                    "跳过催收订单 " + task.getOrderNo() + "： " + dto.getNote());
            return;
        }
        if (BillingConstants.DUNNING_PENDING.equals(dto.getStatus())) {
            // 恢复：重新排到"下一次提醒时间"，不立刻发
            LocalDateTime nextRunAt = LocalDateTime.now().plusHours(1);
            final int[] rows = {0};
            TenantContext.runAs(task.getTenantId(), () ->
                    rows[0] = dunningTaskMapper.restore(id, nextRunAt));
            if (rows[0] == 0) {
                throw BusinessException.conflict("只有已跳过或已发送的任务可以恢复");
            }
            auditLogService.success("DUNNING_RESTORE", "DUNNING", id,
                    "恢复催收订单 " + task.getOrderNo() + "： " + dto.getNote());
            return;
        }
        throw BusinessException.badRequest("只允许置为 SKIPPED 或 PENDING");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createTasksForOrder(SubscriptionOrderEntity order) {
        if (order.getPeriodEnd() == null) {
            log.warn("订单缺少服务期，跳过催收任务生成 orderNo={}", order.getOrderNo());
            return;
        }
        // 兜底切租户：调用方通常已在租户上下文里（支付结算），但不依赖这一点
        TenantContext.runAs(order.getTenantId(), () -> doCreateTasks(order));
    }

    private void doCreateTasks(SubscriptionOrderEntity order) {
        LocalDate end = order.getPeriodEnd();
        LocalDateTime now = LocalDateTime.now();
        // 阶段 → 相对 period_end 的天数偏移（负数为到期前）
        Map<String, Integer> stages = new LinkedHashMap<>();
        stages.put(BillingConstants.STAGE_T7, -7);
        stages.put(BillingConstants.STAGE_T3, -3);
        stages.put(BillingConstants.STAGE_T1, -1);
        stages.put(BillingConstants.STAGE_O1, 1);
        stages.put(BillingConstants.STAGE_O7, 7);
        stages.put(BillingConstants.STAGE_SUSPEND, 8);

        for (Map.Entry<String, Integer> entry : stages.entrySet()) {
            LocalDateTime runAt = end.plusDays(entry.getValue()).atTime(REMIND_HOUR, 0);
            // 已经过期的时点不再补建，避免一次性给客户发一堆历史提醒
            if (runAt.isBefore(now)) {
                continue;
            }
            DunningTaskEntity task = new DunningTaskEntity();
            task.setId(idGenerator.nextId());
            task.setTenantId(order.getTenantId());
            task.setOrderNo(order.getOrderNo());
            task.setStage(entry.getKey());
            task.setChannel("BOTH");
            task.setRemindCount(0);
            task.setNextRunAt(runAt);
            task.setStatus(BillingConstants.DUNNING_PENDING);
            try {
                dunningTaskMapper.insert(task);
            } catch (DuplicateKeyException e) {
                // 同一订单同一阶段已存在：重复支付回调会走到这里，正常跳过
                log.debug("催收任务已存在 orderNo={} stage={}", order.getOrderNo(), entry.getKey());
            }
        }
    }

    @Override
    public void markDoneByOrder(String orderNo) {
        int rows = dunningTaskMapper.markDoneByOrder(orderNo);
        if (rows > 0) {
            log.info("订单 {} 已完成支付/退款，关闭 {} 条催收任务", orderNo, rows);
        }
    }

    @Override
    public int scanDue() {
        List<DunningTaskEntity> due = dunningTaskMapper.selectDue(LocalDateTime.now(), 50);
        int handled = 0;
        for (DunningTaskEntity task : due) {
            // 每条任务都在自己的租户上下文里执行：claim / markSent 都写 tenant_id 非空的表
            final boolean[] ok = {false};
            TenantContext.runAs(task.getTenantId(), () -> {
                // 抢占失败说明别的实例正在处理，跳过
                if (dunningTaskMapper.claim(task.getId()) == 0) {
                    return;
                }
                try {
                    if (BillingConstants.STAGE_SUSPEND.equals(task.getStage())) {
                        suspendTenant(task);
                    }
                    if (sendWithRetry(task)) {
                        dunningTaskMapper.markSent(task.getId(), nvl(task.getRemindCount()) + 1);
                        ok[0] = true;
                    } else {
                        dunningTaskMapper.markSkipped(task.getId(),
                                "连续 " + MAX_SEND_ATTEMPTS + " 次发送失败");
                    }
                } catch (Exception e) {
                    // 单条失败不能影响其余任务，记日志后置 SKIPPED，运营能在看板看到原因
                    log.error("催收任务执行失败 id={} orderNo={}", task.getId(), task.getOrderNo(), e);
                    dunningTaskMapper.markSkipped(task.getId(), "执行异常：" + e.getMessage());
                }
            });
            if (ok[0]) {
                handled++;
            }
        }
        return handled;
    }

    // 停服：逾期 O7 仍未付款，把租户置 SUSPENDED 并写审计 + 通知客服
    private void suspendTenant(DunningTaskEntity task) {
        String status = tenantSuspendMapper.selectStatus(task.getTenantId());
        if (status == null) {
            log.warn("停服时租户不存在 tenantId={}", task.getTenantId());
            return;
        }
        if ("CANCELLED".equals(status)) {
            log.info("租户已注销，跳过停服 tenantId={}", task.getTenantId());
            return;
        }
        if ("SUSPENDED".equals(status)) {
            // 已经停过，不重复写审计
            return;
        }
        tenantSuspendMapper.suspendTenant(task.getTenantId());
        auditLogService.record("OPERATION", BillingConstants.OPERATOR_SYSTEM, null, task.getTenantId(),
                "TENANT_SUSPEND", "TENANT", task.getTenantId(), "SUCCESS",
                "订单 " + task.getOrderNo() + " 逾期超过 7 天未付款，自动停服");
        log.warn("租户 {} 因订单 {} 逾期停服", task.getTenantId(), task.getOrderNo());
    }

    // 发送带重试：瞬时故障（模板服务抖动、序列化异常）重试 3 次，仍失败才算失败
    private boolean sendWithRetry(DunningTaskEntity task) {
        for (int attempt = 1; attempt <= MAX_SEND_ATTEMPTS; attempt++) {
            try {
                send(task);
                return true;
            } catch (Exception e) {
                log.warn("催收发送失败 第 {} 次 id={} err={}", attempt, task.getId(), e.getMessage());
            }
        }
        return false;
    }

    // 发送：写 outbox，由 NotifyListener 渲染模板后落站内信
    private void send(DunningTaskEntity task) {
        NotificationDispatchDTO dispatch = new NotificationDispatchDTO();
        dispatch.setTenantId(task.getTenantId());
        // 停服阶段用单独模板，文案不同：一个是提醒续费，一个是告知已停服
        dispatch.setTemplateCode(BillingConstants.STAGE_SUSPEND.equals(task.getStage())
                ? "DUNNING_SUSPEND" : "DUNNING_REMIND");
        dispatch.setScene(BillingConstants.SCENE_BILLING);
        dispatch.setReceivers("TENANT_ADMIN");
        dispatch.setBizType("DUNNING");
        dispatch.setBizNo(task.getOrderNo());
        dispatch.setLinkUrl("/billing/orders/" + task.getOrderNo());
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("orderNo", task.getOrderNo());
        variables.put("stage", task.getStage());
        dispatch.setVariables(variables);

        final String routingKey = "billing.notification.dunning";
        TenantContext.runAs(task.getTenantId(), () ->
                outboxService.append("ORDER", task.getOrderNo(), "DUNNING_REMIND",
                        routingKey, toMap(dispatch)));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(NotificationDispatchDTO dispatch) {
        return objectMapper.convertValue(dispatch, Map.class);
    }

    private int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    // 仅用于把变量打进事件负载时保持可读；当前未直接使用，保留给排障扩展
    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("催收事件负载序列化失败", e);
        }
    }
}
