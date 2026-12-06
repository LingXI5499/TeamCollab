package com.teamcollab.controller.audit;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ExportCreateDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.audit.ExportService;
import com.teamcollab.vo.ExportTaskVO;
import com.teamcollab.vo.OperationLogVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

// 审计接口：只读检索 + 导出取证。
// 没有"删除日志"和"修改日志"的入口——审计能被改就失去取证价值。
@RestController
public class AuditController {

    private final AuditLogService auditLogService;
    private final ExportService exportService;

    public AuditController(AuditLogService auditLogService, ExportService exportService) {
        this.auditLogService = auditLogService;
        this.exportService = exportService;
    }

    // 平台审计：跨租户检索，可按租户筛选
    @GetMapping("/api/platform/audit-logs")
    @RequirePerm("platform:audit:view")
    public PageResult<OperationLogVO> platformLogs(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String logType,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) Long actorId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return auditLogService.query(tenantId, logType, action, actorType, actorId, from, to,
                page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 平台导出取证：必须二次确认（前端弹确认框后带 confirm=true）
    @PostMapping("/api/platform/audit-logs/export")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @RequirePerm("platform:audit:view")
    public ExportTaskVO exportAsEvidence(@RequestParam(defaultValue = "false") boolean confirm,
                                         @RequestParam(required = false) Long tenantId) {
        if (!confirm) {
            throw new com.teamcollab.exception.BusinessException(
                    com.teamcollab.enums.ResultCode.BAD_REQUEST, "导出审计取证需二次确认");
        }
        ExportCreateDTO dto = new ExportCreateDTO();
        dto.setExportType("AUDIT_LOG");
        dto.setFormat("CSV");
        // 平台导出取全局，租户导出在该租户上下文里由 ExportService 自动限制
        dto.setParamsJson(tenantId == null ? null : "{\"tenantId\":" + tenantId + "}");
        return exportService.create(dto);
    }

    // 租户审计：只能看自己租户（tenantId 由登录态决定，不接受前端传）
    @GetMapping("/api/audit-logs")
    @RequirePerm("team:audit:view")
    public PageResult<OperationLogVO> tenantLogs(
            @RequestParam(required = false) String logType,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long tenantId = com.teamcollab.context.TenantContext.get();
        return auditLogService.query(tenantId, logType, action, actorType, null, from, to,
                page, size <= 0 ? 20 : Math.min(size, 100));
    }

    @PostMapping("/api/audit-logs/export")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @RequirePerm("team:audit:export")
    public ExportTaskVO exportTenantLogs(@RequestParam(defaultValue = "false") boolean confirm) {
        if (!confirm) {
            throw new com.teamcollab.exception.BusinessException(
                    com.teamcollab.enums.ResultCode.BAD_REQUEST, "导出审计记录需二次确认");
        }
        ExportCreateDTO dto = new ExportCreateDTO();
        dto.setExportType("AUDIT_LOG");
        dto.setFormat("CSV");
        return exportService.create(dto);
    }
}
