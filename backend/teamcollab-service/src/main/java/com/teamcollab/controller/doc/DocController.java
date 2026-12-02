package com.teamcollab.controller.doc;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.DocCommentCreateDTO;
import com.teamcollab.dto.DocCommentResolveDTO;
import com.teamcollab.dto.DocPublishDTO;
import com.teamcollab.dto.DocSaveDTO;
import com.teamcollab.service.doc.DocService;
import com.teamcollab.vo.DocCommentVO;
import com.teamcollab.vo.DocDetailVO;
import com.teamcollab.vo.DocSaveResultVO;
import com.teamcollab.vo.DocVersionVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

// 单篇文档接口：详情、保存草稿、发布、版本、评论、单篇导出。
@RestController
@RequestMapping("/api/docs")
public class DocController {

    private final DocService docService;

    public DocController(DocService docService) {
        this.docService = docService;
    }

    @GetMapping("/{docId}")
    @RequirePerm("project:doc:view")
    public DocDetailVO detail(@PathVariable Long docId) {
        return docService.detail(docId);
    }

    // 保存草稿：整篇覆盖 + version 乐观锁；协同编辑走 WS，不走这里
    @PutMapping("/{docId}/content")
    @RequirePerm("project:doc:edit")
    public DocSaveResultVO save(@PathVariable Long docId, @Valid @RequestBody DocSaveDTO dto) {
        return docService.saveDraft(docId, dto);
    }

    // 发布：落历史版本
    @PostMapping("/{docId}/versions")
    @RequirePerm("project:doc:edit")
    public DocVersionVO publish(@PathVariable Long docId, @Valid @RequestBody DocPublishDTO dto) {
        return docService.publish(docId, dto);
    }

    // 版本列表；同时给 from/to 时返回行级 diff
    @GetMapping("/{docId}/versions")
    @RequirePerm("project:doc:view")
    public List<DocVersionVO> versions(@PathVariable Long docId,
                                       @RequestParam(required = false) Integer from,
                                       @RequestParam(required = false) Integer to,
                                       @RequestParam(defaultValue = "20") int limit) {
        return docService.versions(docId, from, to, limit);
    }

    @GetMapping("/{docId}/comments")
    @RequirePerm("project:doc:view")
    public List<DocCommentVO> comments(@PathVariable Long docId) {
        return docService.comments(docId);
    }

    @PostMapping("/{docId}/comments")
    @RequirePerm("project:doc:view")
    public DocCommentVO addComment(@PathVariable Long docId,
                                   @Valid @RequestBody DocCommentCreateDTO dto) {
        return docService.addComment(docId, dto);
    }

    // 标记解决 / 重新打开
    @PutMapping("/{docId}/comments/{commentId}")
    @RequirePerm("project:doc:view")
    public DocCommentVO resolveComment(@PathVariable Long docId,
                                       @PathVariable Long commentId,
                                       @Valid @RequestBody DocCommentResolveDTO dto) {
        return docService.resolveComment(docId, commentId, Boolean.TRUE.equals(dto.getResolved()));
    }

    // 单篇导出：当前只支持 markdown（pdf/docx 需要渲染引擎，未接）
    @GetMapping("/{docId}/export")
    @RequirePerm("project:doc:view")
    public ResponseEntity<byte[]> export(@PathVariable Long docId,
                                         @RequestParam(defaultValue = "md") String format) {
        if (!"md".equalsIgnoreCase(format)) {
            throw new com.teamcollab.exception.BusinessException(
                    com.teamcollab.enums.ResultCode.BAD_REQUEST,
                    "单篇导出当前只支持 markdown，pdf/docx 需接入渲染引擎后再开放");
        }
        byte[] content = docService.exportMarkdown(docId);
        String fileName = "doc-" + docId + ".md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename*=UTF-8''" + URLEncoder.encode(fileName, StandardCharsets.UTF_8))
                .contentType(MediaType.TEXT_MARKDOWN)
                .body(content);
    }
}
