package com.teamcollab.service.audit.impl;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.ExportCreateDTO;
import com.teamcollab.dto.NotificationDispatchDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.audit.ExportTaskMapper;
import com.teamcollab.pojo.entity.ExportTaskEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.audit.ExportService;
import com.teamcollab.service.billing.BizNoService;
import com.teamcollab.service.doc.DocService;
import com.teamcollab.service.file.ObjectStorageService;
import com.teamcollab.service.notification.NotificationService;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.ExportTaskVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 导出中心实现。
// 当前支持 AUDIT_LOG（审计日志）与 ORDER_LIST（订单流水）两类，都用 CSV；
// 其余类型（项目报告、任务清单、成员负载、文档打包、租户数据）依赖线 2 与文档模块，
// 未实现时直接 400 并说明原因，不返回一个空文件糊弄人。
@Service
public class ExportServiceImpl implements ExportService {

    private static final Logger log = LoggerFactory.getLogger(ExportServiceImpl.class);

    // 单次导出行数上限
    private static final int MAX_ROWS = 100_000;
    // 文件保留 7 天
    private static final int KEEP_DAYS = 7;
    // 下载签名 5 分钟
    private static final Duration DOWNLOAD_TTL = Duration.ofMinutes(5);

    private final ExportTaskMapper exportTaskMapper;
    private final ObjectStorageService storageService;
    private final DocService docService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final OutboxService outboxService;
    private final BizNoService bizNoService;
    private final IdGenerator idGenerator;
    private final JdbcTemplate jdbcTemplate;

    public ExportServiceImpl(ExportTaskMapper exportTaskMapper,
                             ObjectStorageService storageService,
                             DocService docService,
                             AuditLogService auditLogService,
                             NotificationService notificationService,
                             OutboxService outboxService,
                             BizNoService bizNoService,
                             IdGenerator idGenerator,
                             JdbcTemplate jdbcTemplate) {
        this.exportTaskMapper = exportTaskMapper;
        this.storageService = storageService;
        this.docService = docService;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.outboxService = outboxService;
        this.bizNoService = bizNoService;
        this.idGenerator = idGenerator;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExportTaskVO create(ExportCreateDTO dto) {
        LoginUser user = UserContext.require();
        String type = dto.getExportType();
        if (!supported(type)) {
            throw BusinessException.badRequest("暂不支持的导出类型：" + type
                    + "（当前支持 AUDIT_LOG、ORDER_LIST、WIKI_PACKAGE）");
        }

        ExportTaskEntity task = new ExportTaskEntity();
        task.setId(idGenerator.nextId());
        task.setTenantId(user.getTenantId());
        task.setTaskNo(bizNoService.nextExportNo());
        task.setExportType(type);
        task.setBizId(dto.getBizId());
        task.setParamsJson(dto.getParamsJson());
        task.setFormat(dto.getFormat() == null ? "CSV" : dto.getFormat());
        task.setStatus("PENDING");
        task.setRequestedBy(user.isPlatformAdmin() ? "PLATFORM_ADMIN" : "TENANT_MEMBER");
        task.setRequesterId(user.isPlatformAdmin() ? user.getPrincipalId() : user.getTenantMemberId());
        task.setFileSize(0L);
        task.setRowCount(0);
        exportTaskMapper.insert(task);

        // 异步执行：写 outbox，由 OutboxRelayJob 投递到 q.export.run
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskNo", task.getTaskNo());
        payload.put("exportType", type);
        payload.put("tenantId", task.getTenantId());
        outboxService.append("EXPORT", task.getTaskNo(), "EXPORT_REQUESTED",
                "export.requested", payload);

        auditLogService.success("EXPORT_CREATE", "EXPORT_TASK", task.getId(),
                "发起导出 " + type + "，任务号 " + task.getTaskNo());
        return toVO(task);
    }

    @Override
    public PageResult<ExportTaskVO> myExports(int page, int size) {
        LoginUser user = UserContext.require();
        String requesterType = user.isPlatformAdmin() ? "PLATFORM_ADMIN" : "TENANT_MEMBER";
        Long requesterId = user.isPlatformAdmin() ? user.getPrincipalId() : user.getTenantMemberId();
        int offset = (page - 1) * size;
        List<ExportTaskEntity> rows = exportTaskMapper.selectByRequester(requesterType, requesterId, offset, size);
        long total = exportTaskMapper.countByRequester(requesterType, requesterId);
        List<ExportTaskVO> items = new ArrayList<>(rows.size());
        for (ExportTaskEntity row : rows) {
            items.add(toVO(row));
        }
        return PageResult.of(page, size, total, items);
    }

    @Override
    public ExportTaskVO detail(Long id) {
        return toVO(requireTask(id));
    }

    @Override
    public String downloadUrl(Long id) {
        ExportTaskEntity task = requireTask(id);
        if (!"SUCCESS".equals(task.getStatus())) {
            throw BusinessException.conflict("导出未完成或已失败，当前状态：" + task.getStatus());
        }
        if (task.getExpireAt() != null && task.getExpireAt().isBefore(LocalDateTime.now())) {
            throw BusinessException.conflict("导出文件已过期（保留 " + KEEP_DAYS + " 天），请重新导出");
        }
        String ext = "ZIP".equalsIgnoreCase(task.getFormat()) ? ".zip" : ".csv";
        return storageService.signedUrl(task.getFileKey(), DOWNLOAD_TTL,
                task.getExportType() + "-" + task.getTaskNo() + ext);
    }

    @Override
    public void execute(String taskNo) {
        ExportTaskEntity task = exportTaskMapper.selectByTaskNo(taskNo);
        if (task == null) {
            throw new IllegalStateException("导出任务不存在：" + taskNo);
        }
        // 抢占失败说明已被处理或正在处理，直接返回，避免重复生成文件
        if (exportTaskMapper.claim(task.getId()) == 0) {
            log.info("导出任务已被处理，跳过 taskNo={} status={}", taskNo, task.getStatus());
            return;
        }

        try {
            // 租户数据导出必须在该租户上下文里查，否则拦截器会过滤成空集
            final ExportResult[] holder = new ExportResult[1];
            Runnable job = () -> holder[0] = generate(task);
            if (task.getTenantId() == null) {
                job.run();
            } else {
                TenantContext.runAs(task.getTenantId(), job);
            }

            ExportResult result = holder[0];
            // 扩展名与 Content-Type 跟着格式走：zip 包不能叫 .csv，浏览器会当文本打开
            boolean zip = "ZIP".equalsIgnoreCase(task.getFormat());
            String ext = zip ? ".zip" : ".csv";
            String key = "export/" + (task.getTenantId() == null ? "platform" : "tenant/" + task.getTenantId())
                    + "/" + task.getTaskNo() + ext;
            storageService.put(key, result.content, zip ? "application/zip" : "text/csv;charset=UTF-8");
            exportTaskMapper.markSuccess(task.getId(), key, result.content.length, result.rowCount,
                    LocalDateTime.now().plusDays(KEEP_DAYS));

            auditLogService.record("OPERATION", task.getRequestedBy(), task.getRequesterId(), task.getTenantId(),
                    "EXPORT_DONE", "EXPORT_TASK", task.getId(), "SUCCESS",
                    "导出完成 " + task.getExportType() + "，共 " + result.rowCount + " 行");
            notifyRequester(task, result.rowCount);
        } catch (Exception e) {
            // 失败要落库并通知：导出错一次就要重跑，不能让用户对着"进行中"干等
            log.error("导出任务执行失败 taskNo={}", taskNo, e);
            exportTaskMapper.markFailed(task.getId(), truncate(e.getMessage()));
            auditLogService.record("OPERATION", task.getRequestedBy(), task.getRequesterId(), task.getTenantId(),
                    "EXPORT_FAILED", "EXPORT_TASK", task.getId(), "FAIL",
                    "导出失败：" + e.getMessage());
        }
    }

    @Override
    public int expireTasks() {
        return exportTaskMapper.markExpired(LocalDateTime.now());
    }

    // ---- 各类型导出的具体实现 ----

    private ExportResult generate(ExportTaskEntity task) {
        switch (task.getExportType()) {
            case "AUDIT_LOG":
                return exportAuditLog(task);
            case "ORDER_LIST":
                return exportOrders(task);
            case "WIKI_PACKAGE":
                // 文档库打包：zip 内保留"父目录/子文档.md"结构
                if (task.getBizId() == null) {
                    throw BusinessException.badRequest("导出文档库需要指定项目 ID");
                }
                return new ExportResult(docService.exportProjectZip(task.getBizId()), 0);
            default:
                throw BusinessException.badRequest("暂不支持的导出类型：" + task.getExportType());
        }
    }

    // 审计日志导出：只追加的表，按时间倒序取最近的记录
    private ExportResult exportAuditLog(ExportTaskEntity task) {
        StringBuilder sb = new StringBuilder();
        // Excel 打开 UTF-8 CSV 需要 BOM，否则中文乱码
        sb.append('\uFEFF');
        sb.append("时间,日志类型,操作人类型,操作人ID,动作,对象类型,对象ID,结果,说明\n");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT create_time, log_type, actor_type, actor_id, action, object_type, object_id, "
                        + "result, remark FROM operation_log "
                        + (task.getTenantId() == null ? "" : "WHERE tenant_id = ? ")
                        + "ORDER BY id DESC LIMIT ?",
                buildArgs(task.getTenantId(), MAX_ROWS));
        for (Map<String, Object> row : rows) {
            appendCsv(sb, row.get("create_time"), row.get("log_type"), row.get("actor_type"),
                    row.get("actor_id"), row.get("action"), row.get("object_type"),
                    row.get("object_id"), row.get("result"), row.get("remark"));
        }
        return new ExportResult(sb.toString().getBytes(StandardCharsets.UTF_8), rows.size());
    }

    // 订单流水导出：客户端成交明细，财务对账要用
    private ExportResult exportOrders(ExportTaskEntity task) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("订单号,订单类型,套餐,账期月数,席位数,小计,折扣,券抵扣,应付,币种,渠道,状态,支付时间,服务期开始,服务期结束\n");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT order_no, order_type, plan_code, billing_months, seat_count, subtotal, discount, "
                        + "coupon_amount, payable_amount, currency, channel, status, paid_time, "
                        + "period_start, period_end FROM subscription_order "
                        + (task.getTenantId() == null ? "WHERE is_deleted = 0 " : "WHERE is_deleted = 0 AND tenant_id = ? ")
                        + "ORDER BY id DESC LIMIT ?",
                buildArgs(task.getTenantId(), MAX_ROWS));
        for (Map<String, Object> row : rows) {
            appendCsv(sb, row.get("order_no"), row.get("order_type"), row.get("plan_code"),
                    row.get("billing_months"), row.get("seat_count"), row.get("subtotal"),
                    row.get("discount"), row.get("coupon_amount"), row.get("payable_amount"),
                    row.get("currency"), row.get("channel"), row.get("status"),
                    row.get("paid_time"), row.get("period_start"), row.get("period_end"));
        }
        return new ExportResult(sb.toString().getBytes(StandardCharsets.UTF_8), rows.size());
    }

    // 有租户时多一个参数，没有时只有 limit
    private Object[] buildArgs(Long tenantId, int limit) {
        return tenantId == null ? new Object[]{limit} : new Object[]{tenantId, limit};
    }

    // CSV 转义：含逗号/引号/换行的字段必须用双引号包起来，内部引号翻倍
    private void appendCsv(StringBuilder sb, Object... values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            Object value = values[i];
            String text = value == null ? "" : String.valueOf(value);
            if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
                sb.append('"').append(text.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(text);
            }
        }
        sb.append('\n');
    }

    // 完成通知：走站内信模板，链接指向导出中心
    private void notifyRequester(ExportTaskEntity task, int rowCount) {
        try {
            NotificationDispatchDTO dispatch = new NotificationDispatchDTO();
            dispatch.setTenantId(task.getTenantId());
            dispatch.setTemplateCode("EXPORT_READY");
            dispatch.setScene("TEAM");
            dispatch.setReceivers("EXPLICIT");
            // 平台账号不是 tenant_member，站内信发给租户成员；平台导出只写审计
            if ("TENANT_MEMBER".equals(task.getRequestedBy())) {
                dispatch.setReceiverIds(List.of(task.getRequesterId()));
                dispatch.setBizType("EXPORT");
                dispatch.setBizNo(task.getTaskNo());
                dispatch.setLinkUrl("/exports");
                Map<String, Object> variables = new LinkedHashMap<>();
                variables.put("taskNo", task.getTaskNo());
                variables.put("rowCount", rowCount);
                dispatch.setVariables(variables);
                notificationService.notifyMembers(dispatch);
            }
        } catch (Exception e) {
            // 通知失败不影响导出结果，任务已经 SUCCESS
            log.warn("导出完成通知发送失败 taskNo={} err={}", task.getTaskNo(), e.getMessage());
        }
    }

    private ExportTaskEntity requireTask(Long id) {
        ExportTaskEntity task = exportTaskMapper.selectById(id);
        if (task == null) {
            throw BusinessException.notFound("导出任务不存在");
        }
        return task;
    }

    private boolean supported(String type) {
        return "AUDIT_LOG".equals(type) || "ORDER_LIST".equals(type) || "WIKI_PACKAGE".equals(type);
    }

    private String truncate(String message) {
        if (message == null) {
            return "未知错误";
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private ExportTaskVO toVO(ExportTaskEntity entity) {
        ExportTaskVO vo = new ExportTaskVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    // 生成结果：内容 + 行数，避免到处传两个参数
    private static class ExportResult {
        private final byte[] content;
        private final int rowCount;

        ExportResult(byte[] content, int rowCount) {
            this.content = content;
            this.rowCount = rowCount;
        }
    }
}
