package com.teamcollab.controller.doc;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.DocCreateDTO;
import com.teamcollab.dto.ExportCreateDTO;
import com.teamcollab.service.audit.ExportService;
import com.teamcollab.service.doc.DocService;
import com.teamcollab.vo.DocSearchItemVO;
import com.teamcollab.vo.DocTreeVO;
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

import java.util.List;

// 项目文档库接口：文档树、新建、检索、整库导出。
// 检索与导出都先按 project_id 过滤，再校验权限——ES 不承担鉴权，这里也不。
@RestController
@RequestMapping("/api/projects/{projectId}/docs")
public class ProjectDocController {

    private final DocService docService;
    private final ExportService exportService;

    public ProjectDocController(DocService docService, ExportService exportService) {
        this.docService = docService;
        this.exportService = exportService;
    }

    // 文档树：只给标题/状态/更新时间，不含正文
    @GetMapping
    @RequirePerm("project:doc:view")
    public List<DocTreeVO> tree(@PathVariable Long projectId) {
        return docService.tree(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("project:doc:edit")
    public Object create(@PathVariable Long projectId, @Valid @RequestBody DocCreateDTO dto) {
        return docService.create(projectId, dto);
    }

    @GetMapping("/search")
    @RequirePerm("project:doc:view")
    public List<DocSearchItemVO> search(@PathVariable Long projectId, @RequestParam String q) {
        return docService.search(projectId, q);
    }

    // 整库导出 zip：异步任务，完成发通知（保留目录结构）
    @GetMapping("/export")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @RequirePerm("project:doc:view")
    public ExportTaskVO export(@PathVariable Long projectId) {
        ExportCreateDTO dto = new ExportCreateDTO();
        dto.setExportType("WIKI_PACKAGE");
        dto.setFormat("ZIP");
        dto.setBizId(projectId);
        return exportService.create(dto);
    }
}
