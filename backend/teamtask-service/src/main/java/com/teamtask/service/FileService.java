package com.teamtask.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.teamtask.common.context.TenantContext;
import com.teamtask.common.context.UserContext;
import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;
import com.teamtask.mapper.ProjectFileMapper;
import com.teamtask.mapper.ProjectFolderMapper;
import com.teamtask.mapper.ProjectSummaryMapper;
import com.teamtask.mapper.TenantUserMapper;
import com.teamtask.pojo.dto.FolderRequest;
import com.teamtask.pojo.dto.SummaryRequest;
import com.teamtask.pojo.entity.ProjectFile;
import com.teamtask.pojo.entity.ProjectFolder;
import com.teamtask.pojo.entity.ProjectSummary;
import com.teamtask.pojo.entity.TenantUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FileService {

    private final ProjectFolderMapper folderMapper;
    private final ProjectFileMapper fileMapper;
    private final ProjectSummaryMapper summaryMapper;
    private final TenantUserMapper userMapper;
    private final PermissionService permissionService;
    private final TenantGuard tenantGuard;

    @Value("${teamtask.storage.path:./storage}")
    private String storagePath;

    public List<ProjectFolder> folders(Long projectId) {
        permissionService.requireProjectMember(projectId);
        return folderMapper.selectList(new LambdaQueryWrapper<ProjectFolder>()
                .eq(ProjectFolder::getProjectId, projectId)
                .orderByAsc(ProjectFolder::getId));
    }

    public ProjectFolder createFolder(Long projectId, FolderRequest request) {
        permissionService.requireProjectMember(projectId);
        tenantGuard.requireWritable();
        ProjectFolder folder = new ProjectFolder();
        folder.setTenantId(TenantContext.requireTenantId());
        folder.setProjectId(projectId);
        folder.setParentId(request.getParentId());
        folder.setName(request.getName());
        folder.setCreatedBy(UserContext.userId());
        folderMapper.insert(folder);
        return folder;
    }

    public void deleteFolder(Long projectId, Long folderId) {
        permissionService.requireProjectMember(projectId);
        tenantGuard.requireWritable();
        Long children = folderMapper.selectCount(new LambdaQueryWrapper<ProjectFolder>()
                .eq(ProjectFolder::getParentId, folderId));
        Long files = fileMapper.selectCount(new LambdaQueryWrapper<ProjectFile>()
                .eq(ProjectFile::getFolderId, folderId));
        if ((children != null && children > 0) || (files != null && files > 0)) {
            throw new BusinessException(ResultCode.STATUS_INVALID, "文件夹非空，不能删除");
        }
        folderMapper.deleteById(folderId);
    }

    public List<ProjectFile> files(Long projectId, Long folderId) {
        permissionService.requireProjectMember(projectId);
        LambdaQueryWrapper<ProjectFile> wrapper = new LambdaQueryWrapper<ProjectFile>()
                .eq(ProjectFile::getProjectId, projectId);
        if (folderId != null) {
            wrapper.eq(ProjectFile::getFolderId, folderId);
        }
        wrapper.orderByDesc(ProjectFile::getId);
        List<ProjectFile> files = fileMapper.selectList(wrapper);
        Map<Long, String> names = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        files.forEach(f -> f.setUploaderName(names.get(f.getUploaderId())));
        return files;
    }

    public ProjectFile upload(Long projectId, Long folderId, MultipartFile multipartFile) {
        permissionService.requireProjectMember(projectId);
        tenantGuard.requireWritable();
        if (multipartFile == null || multipartFile.isEmpty()) {
            throw new BusinessException(ResultCode.FILE_ERROR, "文件为空");
        }
        if (folderId != null) {
            ProjectFolder folder = folderMapper.selectById(folderId);
            if (folder == null || !folder.getProjectId().equals(projectId)) {
                throw new BusinessException(ResultCode.NOT_FOUND, "文件夹不存在");
            }
        }
        String original = StringUtils.hasText(multipartFile.getOriginalFilename())
                ? Paths.get(multipartFile.getOriginalFilename()).getFileName().toString() : "file";
        String relative = TenantContext.requireTenantId() + "/" + projectId + "/"
                + UUID.randomUUID().toString().replace("-", "") + "_" + original;
        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException(ResultCode.FILE_ERROR, "非法文件路径");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.copy(multipartFile.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BusinessException(ResultCode.FILE_ERROR, "文件保存失败");
        }
        ProjectFile file = new ProjectFile();
        file.setTenantId(TenantContext.requireTenantId());
        file.setProjectId(projectId);
        file.setFolderId(folderId);
        file.setName(original);
        file.setPath(relative);
        file.setSize(multipartFile.getSize());
        file.setMimeType(multipartFile.getContentType());
        file.setUploaderId(UserContext.userId());
        fileMapper.insert(file);
        file.setUploaderName(UserContext.require().getNickname());
        return file;
    }

    public Resource download(Long fileId) {
        ProjectFile file = fileMapper.selectById(fileId);
        if (file == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        permissionService.requireProjectMember(file.getProjectId());
        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        Path target = root.resolve(file.getPath()).normalize();
        if (!target.startsWith(root) || Files.notExists(target)) {
            throw new BusinessException(ResultCode.FILE_ERROR, "文件不存在");
        }
        return new FileSystemResource(target);
    }

    public String fileName(Long fileId) {
        ProjectFile file = fileMapper.selectById(fileId);
        return file == null ? "file" : file.getName();
    }

    public void deleteFile(Long fileId) {
        ProjectFile file = fileMapper.selectById(fileId);
        if (file == null) {
            return;
        }
        permissionService.requireProjectMember(file.getProjectId());
        tenantGuard.requireWritable();
        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        Path target = root.resolve(file.getPath()).normalize();
        if (target.startsWith(root)) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
            }
        }
        fileMapper.deleteById(fileId);
    }

    public List<ProjectSummary> summaries(Long projectId) {
        permissionService.requireProjectMember(projectId);
        List<ProjectSummary> summaries = summaryMapper.selectList(new LambdaQueryWrapper<ProjectSummary>()
                .eq(ProjectSummary::getProjectId, projectId)
                .orderByDesc(ProjectSummary::getId));
        Map<Long, String> names = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(TenantUser::getId, TenantUser::getNickname));
        summaries.forEach(s -> s.setAuthorName(names.get(s.getAuthorId())));
        return summaries;
    }

    public ProjectSummary createSummary(Long projectId, SummaryRequest request) {
        permissionService.requireProjectMember(projectId);
        tenantGuard.requireWritable();
        ProjectSummary summary = new ProjectSummary();
        summary.setTenantId(TenantContext.requireTenantId());
        summary.setProjectId(projectId);
        summary.setTitle(request.getTitle());
        summary.setContent(request.getContent());
        summary.setAuthorId(UserContext.userId());
        summaryMapper.insert(summary);
        summary.setAuthorName(UserContext.require().getNickname());
        return summary;
    }

    public ProjectSummary updateSummary(Long id, SummaryRequest request) {
        ProjectSummary summary = summaryMapper.selectById(id);
        if (summary == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        permissionService.requireProjectMember(summary.getProjectId());
        tenantGuard.requireWritable();
        summary.setTitle(request.getTitle());
        summary.setContent(request.getContent());
        summary.setUpdatedAt(LocalDateTime.now());
        summaryMapper.updateById(summary);
        return summary;
    }

    public void deleteSummary(Long id) {
        ProjectSummary summary = summaryMapper.selectById(id);
        if (summary == null) {
            return;
        }
        permissionService.requireProjectMember(summary.getProjectId());
        tenantGuard.requireWritable();
        summaryMapper.deleteById(id);
    }
}
