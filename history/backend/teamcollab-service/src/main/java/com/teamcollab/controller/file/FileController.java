package com.teamcollab.controller.file;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.FileCheckHashDTO;
import com.teamcollab.dto.FileUploadConfirmDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.service.file.FileService;
import com.teamcollab.vo.FileCheckResultVO;
import com.teamcollab.vo.FilePreviewVO;
import com.teamcollab.vo.FileVO;
import com.teamcollab.vo.FileVersionVO;
import com.teamcollab.vo.UploadTicketVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// 项目文件接口：秒传预检、直传凭证、上传确认、下载/预览、版本、回滚、删除。
// 二进制全程不经过应用服务器（直传），这里只处理凭证与元数据。
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    // 秒传预检：命中则直接建好记录，前端不必再传二进制
    @PostMapping("/check-hash")
    @RequirePerm("project:file:upload")
    public FileCheckResultVO checkHash(@Valid @RequestBody FileCheckHashDTO dto) {
        return fileService.checkHash(requireProjectId(dto.getProjectId()), dto);
    }

    // 取直传凭证。
    // 契约里写的是 /api/files/{fileId}/upload-tickets，但"新文件"此刻还没有 fileId，
    // 路径参数实际是目录 ID，语义容易误读，因此改为按项目 + 目录取凭证，并同步到
    // docs/api-design.md §12.4。>20MB 时前端按 part 拆分，用同一凭证分段 PUT。
    @PostMapping("/projects/{projectId}/upload-tickets")
    @RequirePerm("project:file:upload")
    public UploadTicketVO uploadTicket(@PathVariable Long projectId,
                                       @RequestParam Long folderId,
                                       @RequestParam String fileName) {
        return fileService.uploadTicket(projectId, folderId, fileName, null);
    }

    // 上传确认：落元数据 + 生成新版本（同目录同名走覆盖上传）
    @PostMapping("/upload-confirmations")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("project:file:upload")
    public FileVO confirm(@Valid @RequestBody FileUploadConfirmDTO dto) {
        return fileService.confirmUpload(requireProjectId(dto.getProjectId()), dto);
    }

    // 覆盖上传：目录与文件名沿用已有文件，只换内容
    @PutMapping("/{fileId}/content")
    @RequirePerm("project:file:upload")
    public FileVO overwrite(@PathVariable Long fileId, @Valid @RequestBody FileUploadConfirmDTO dto) {
        FileVO existing = fileService.files(requireProjectId(dto.getProjectId()), dto.getFolderId())
                .stream().filter(f -> f.getId().equals(fileId)).findFirst()
                .orElseThrow(() -> BusinessException.notFound("文件不存在"));
        dto.setFileName(existing.getFileName());
        dto.setFolderId(existing.getFolderId());
        return fileService.confirmUpload(requireProjectId(dto.getProjectId()), dto);
    }

    @GetMapping("/{fileId}/download-url")
    @RequirePerm("project:file:view")
    public Map<String, String> downloadUrl(@PathVariable Long fileId,
                                           @RequestParam(required = false) Integer versionNo) {
        return Map.of("url", fileService.downloadUrl(fileId, versionNo), "expiresInSeconds", "300");
    }

    // 预览：图片/PDF 直接给签名地址；Office 返回 converting=true
    @GetMapping("/{fileId}/preview-url")
    @RequirePerm("project:file:view")
    public ResponseEntity<FilePreviewVO> previewUrl(@PathVariable Long fileId) {
        FilePreviewVO vo = fileService.previewUrl(fileId);
        // Office 转 PDF 未就绪用 202，与契约一致
        return vo.isConverting()
                ? ResponseEntity.status(HttpStatus.ACCEPTED).body(vo)
                : ResponseEntity.ok(vo);
    }

    @GetMapping("/{fileId}/versions")
    @RequirePerm("project:file:view")
    public List<FileVersionVO> versions(@PathVariable Long fileId) {
        return fileService.versions(fileId);
    }

    // 回滚到历史版本（契约外的补充接口，已同步文档）
    @PostMapping("/{fileId}/versions/{versionNo}/rollback")
    @RequirePerm("project:file:manage")
    public FileVO rollback(@PathVariable Long fileId, @PathVariable Integer versionNo) {
        return fileService.rollback(fileId, versionNo);
    }

    @DeleteMapping("/{fileId}")
    @RequirePerm("project:file:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long fileId) {
        fileService.delete(fileId);
    }

    private Long requireProjectId(Long projectId) {
        if (projectId == null) {
            throw new BusinessException(com.teamcollab.enums.ResultCode.BAD_REQUEST, "缺少 projectId");
        }
        return projectId;
    }
}
