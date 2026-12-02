package com.teamcollab.controller.audit;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ExportCreateDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.ExportService;
import com.teamcollab.vo.ExportTaskVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// 导出中心接口。
// POST 返回 202 + taskId（不是 200：任务已受理但还没跑完），
// 前端据此轮询 GET /{id}，或用通知中心的推送。
@RestController
@RequestMapping("/api/exports")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @RequirePerm(value = {"team:audit:view", "team:billing:view", "platform:audit:view",
            "platform:order:view"}, logical = RequirePerm.Logical.OR)
    public ExportTaskVO create(@Valid @RequestBody ExportCreateDTO dto) {
        return exportService.create(dto);
    }

    @GetMapping
    @RequirePerm(value = {"team:audit:view", "team:billing:view", "platform:audit:view",
            "platform:order:view"}, logical = RequirePerm.Logical.OR)
    public PageResult<ExportTaskVO> list(@RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return exportService.myExports(page, size <= 0 ? 20 : Math.min(size, 100));
    }

    @GetMapping("/{id}")
    @RequirePerm(value = {"team:audit:view", "team:billing:view", "platform:audit:view",
            "platform:order:view"}, logical = RequirePerm.Logical.OR)
    public ExportTaskVO detail(@PathVariable Long id) {
        return exportService.detail(id);
    }

    // 5 分钟签名下载地址；文件 7 天过期
    @GetMapping("/{id}/download-url")
    @RequirePerm(value = {"team:audit:view", "team:billing:view", "platform:audit:view",
            "platform:order:view"}, logical = RequirePerm.Logical.OR)
    public Map<String, String> downloadUrl(@PathVariable Long id) {
        return Map.of("url", exportService.downloadUrl(id), "expiresInSeconds", "300");
    }
}
