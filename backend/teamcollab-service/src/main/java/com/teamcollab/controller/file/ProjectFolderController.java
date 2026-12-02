package com.teamcollab.controller.file;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.FolderCreateDTO;
import com.teamcollab.service.file.FileService;
import com.teamcollab.vo.FileVO;
import com.teamcollab.vo.FolderVO;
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

// 项目目录接口。目录树一次返回，前端自己组树。
@RestController
@RequestMapping("/api")
public class ProjectFolderController {

    private final FileService fileService;

    public ProjectFolderController(FileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping("/projects/{projectId}/folders")
    @RequirePerm("project:file:view")
    public List<FolderVO> tree(@PathVariable Long projectId) {
        return fileService.folders(projectId);
    }

    @PostMapping("/projects/{projectId}/folders")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("project:file:manage")
    public FolderVO create(@PathVariable Long projectId, @Valid @RequestBody FolderCreateDTO dto) {
        return fileService.createFolder(projectId, dto);
    }

    // 目录下文件列表。folderId=0（根目录）时必须带 projectId，
    // 因为根目录没有对应目录行，无从反查项目。
    @GetMapping("/folders/{folderId}/files")
    @RequirePerm("project:file:view")
    public List<FileVO> files(@PathVariable Long folderId,
                              @RequestParam(required = false) Long projectId) {
        return fileService.files(requireProjectId(projectId), folderId);
    }

    private Long requireProjectId(Long projectId) {
        if (projectId == null) {
            throw new com.teamcollab.exception.BusinessException(
                    com.teamcollab.enums.ResultCode.BAD_REQUEST, "缺少 projectId");
        }
        return projectId;
    }
}
