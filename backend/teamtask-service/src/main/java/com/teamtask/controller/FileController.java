package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.FolderRequest;
import com.teamtask.pojo.dto.SummaryRequest;
import com.teamtask.pojo.entity.ProjectFile;
import com.teamtask.pojo.entity.ProjectFolder;
import com.teamtask.pojo.entity.ProjectSummary;
import com.teamtask.service.FileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @GetMapping("/projects/{projectId}/folders")
    public Result<List<ProjectFolder>> folders(@PathVariable Long projectId) {
        return Result.ok(fileService.folders(projectId));
    }

    @PostMapping("/projects/{projectId}/folders")
    public Result<ProjectFolder> createFolder(@PathVariable Long projectId,
                                              @Valid @RequestBody FolderRequest request) {
        return Result.ok(fileService.createFolder(projectId, request));
    }

    @DeleteMapping("/projects/{projectId}/folders/{folderId}")
    public Result<Void> deleteFolder(@PathVariable Long projectId, @PathVariable Long folderId) {
        fileService.deleteFolder(projectId, folderId);
        return Result.ok();
    }

    @GetMapping("/projects/{projectId}/files")
    public Result<List<ProjectFile>> files(@PathVariable Long projectId,
                                           @RequestParam(required = false) Long folderId) {
        return Result.ok(fileService.files(projectId, folderId));
    }

    @PostMapping("/projects/{projectId}/files")
    public Result<ProjectFile> upload(@PathVariable Long projectId,
                                      @RequestParam(required = false) Long folderId,
                                      @RequestPart("file") MultipartFile file) {
        return Result.ok(fileService.upload(projectId, folderId, file));
    }

    @GetMapping("/files/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        Resource resource = fileService.download(id);
        String fileName = fileService.fileName(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(resource);
    }

    @DeleteMapping("/files/{id}")
    public Result<Void> deleteFile(@PathVariable Long id) {
        fileService.deleteFile(id);
        return Result.ok();
    }

    @GetMapping("/projects/{projectId}/summaries")
    public Result<List<ProjectSummary>> summaries(@PathVariable Long projectId) {
        return Result.ok(fileService.summaries(projectId));
    }

    @PostMapping("/projects/{projectId}/summaries")
    public Result<ProjectSummary> createSummary(@PathVariable Long projectId,
                                                @Valid @RequestBody SummaryRequest request) {
        return Result.ok(fileService.createSummary(projectId, request));
    }

    @PutMapping("/summaries/{id}")
    public Result<ProjectSummary> updateSummary(@PathVariable Long id,
                                                @Valid @RequestBody SummaryRequest request) {
        return Result.ok(fileService.updateSummary(id, request));
    }

    @DeleteMapping("/summaries/{id}")
    public Result<Void> deleteSummary(@PathVariable Long id) {
        fileService.deleteSummary(id);
        return Result.ok();
    }
}
