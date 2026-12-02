package com.teamcollab.service.file.impl;

import com.teamcollab.context.UserContext;
import com.teamcollab.dto.FileCheckHashDTO;
import com.teamcollab.dto.FileUploadConfirmDTO;
import com.teamcollab.dto.FolderCreateDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.file.ProjectFileMapper;
import com.teamcollab.mapper.file.ProjectFileVersionMapper;
import com.teamcollab.mapper.file.ProjectFolderMapper;
import com.teamcollab.pojo.entity.ProjectFileEntity;
import com.teamcollab.pojo.entity.ProjectFileVersionEntity;
import com.teamcollab.pojo.entity.ProjectFolderEntity;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.file.FileService;
import com.teamcollab.service.file.ObjectStorageService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.FileCheckResultVO;
import com.teamcollab.vo.FilePreviewVO;
import com.teamcollab.vo.FileVO;
import com.teamcollab.vo.FileVersionVO;
import com.teamcollab.vo.FolderVO;
import com.teamcollab.vo.UploadTicketVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

// 项目文件服务实现。
// 路径规则：tenant/{tid}/project/{pid}/file/{hash前2}/uuid.ext
// 前两级让"按租户/项目清理数据"与"按哈希前缀分目录"同时成立，
// 单目录文件过多会让对象存储的 list 变慢。
@Service
public class FileServiceImpl implements FileService {

    private static final Logger log = LoggerFactory.getLogger(FileServiceImpl.class);

    // 直传凭证 15 分钟有效
    private static final Duration UPLOAD_TTL = Duration.ofMinutes(15);
    // 下载 5 分钟有效
    private static final Duration DOWNLOAD_TTL = Duration.ofMinutes(5);

    private final ProjectFolderMapper folderMapper;
    private final ProjectFileMapper fileMapper;
    private final ProjectFileVersionMapper versionMapper;
    private final ObjectStorageService storageService;
    private final FileSecurityValidator securityValidator;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;

    public FileServiceImpl(ProjectFolderMapper folderMapper,
                           ProjectFileMapper fileMapper,
                           ProjectFileVersionMapper versionMapper,
                           ObjectStorageService storageService,
                           FileSecurityValidator securityValidator,
                           AuditLogService auditLogService,
                           IdGenerator idGenerator) {
        this.folderMapper = folderMapper;
        this.fileMapper = fileMapper;
        this.versionMapper = versionMapper;
        this.storageService = storageService;
        this.securityValidator = securityValidator;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
    }

    @Override
    public List<FolderVO> folders(Long projectId) {
        List<ProjectFolderEntity> rows = folderMapper.selectByProject(projectId);
        List<FolderVO> items = new ArrayList<>(rows.size());
        for (ProjectFolderEntity row : rows) {
            FolderVO vo = new FolderVO();
            BeanUtils.copyProperties(row, vo);
            vo.setFileCount(fileMapper.countByFolder(projectId, row.getId()));
            items.add(vo);
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FolderVO createFolder(Long projectId, FolderCreateDTO dto) {
        Long parentId = dto.getParentId() == null ? 0L : dto.getParentId();
        if (folderMapper.countByName(projectId, parentId, dto.getFolderName(), null) > 0) {
            throw BusinessException.conflict("同目录下已存在同名文件夹");
        }
        ProjectFolderEntity folder = new ProjectFolderEntity();
        folder.setId(idGenerator.nextId());
        folder.setTenantId(UserContext.tenantId());
        folder.setProjectId(projectId);
        folder.setParentId(parentId);
        folder.setFolderName(dto.getFolderName());
        folder.setSortNo(100);
        folder.setCreatedBy(currentMemberId());
        folderMapper.insert(folder);

        FolderVO vo = new FolderVO();
        BeanUtils.copyProperties(folder, vo);
        vo.setFileCount(0);
        return vo;
    }

    @Override
    public List<FileVO> files(Long projectId, Long folderId) {
        List<ProjectFileEntity> rows = fileMapper.selectByFolder(projectId, folderId == null ? 0L : folderId);
        List<FileVO> items = new ArrayList<>(rows.size());
        for (ProjectFileEntity row : rows) {
            items.add(toVO(row));
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileCheckResultVO checkHash(Long projectId, FileCheckHashDTO dto) {
        securityValidator.assertExtensionAllowed(dto.getFileName());
        FileCheckResultVO result = new FileCheckResultVO();
        ProjectFileEntity existing = fileMapper.selectByProjectAndHash(projectId, dto.getFileHash());
        if (existing == null) {
            result.setHit(false);
            result.setMessage("未命中，请上传文件");
            return result;
        }
        // 命中：复用已有 storage_key 直接建记录，二进制 0 字节传输
        FileVO file = createOrVersion(projectId, dto.getFolderId(), dto.getFileName(),
                dto.getFileSize() == null ? existing.getFileSize() : dto.getFileSize(),
                dto.getFileHash(), dto.getMimeType(), existing.getStorageKey(), "秒传");
        result.setHit(true);
        result.setFile(file);
        result.setMessage("命中已有文件，已完成秒传");
        return result;
    }

    @Override
    public UploadTicketVO uploadTicket(Long projectId, Long folderId, String fileName, Long fileSize) {
        securityValidator.assertExtensionAllowed(fileName);
        String ext = securityValidator.extensionOf(fileName);
        String hashPrefix = "00";
        // key 里带 8 位随机段，避免同名文件在同一前缀目录下冲突
        String key = "tenant/" + UserContext.tenantId()
                + "/project/" + projectId
                + "/file/" + hashPrefix + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + ext;

        UploadTicketVO vo = new UploadTicketVO();
        vo.setKey(key);
        vo.setUploadUrl(storageService.signedUploadUrl(key, UPLOAD_TTL));
        vo.setMethod("PUT");
        vo.setExpiresInSeconds(UPLOAD_TTL.toSeconds());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileVO confirmUpload(Long projectId, FileUploadConfirmDTO dto) {
        securityValidator.assertExtensionAllowed(dto.getFileName());
        String ext = securityValidator.extensionOf(dto.getFileName());

        String storageKey = dto.getStorageKey();
        if (storageKey == null || storageKey.isBlank()) {
            // 没有 key 说明前端跳过了直传（可能是秒传），必须能按哈希找到已有对象
            ProjectFileEntity sameHash = fileMapper.selectByProjectAndHash(projectId, dto.getFileHash());
            if (sameHash == null) {
                throw BusinessException.badRequest("缺少存储 key，且未找到同哈希文件，无法完成上传");
            }
            storageKey = sameHash.getStorageKey();
        } else {
            verifyOwnership(projectId, storageKey);
            verifyMagic(dto.getFileName(), storageKey);
        }

        FileVO file = createOrVersion(projectId, dto.getFolderId(), dto.getFileName(),
                dto.getFileSize() == null ? 0L : dto.getFileSize(),
                dto.getFileHash(), dto.getMimeType(), storageKey, dto.getChangeNote());

        auditLogService.success("FILE_UPLOAD", "PROJECT_FILE", file.getId(),
                "上传文件 " + dto.getFileName() + "（版本 " + file.getVersionNo() + "）");
        return file;
    }

    @Override
    public String downloadUrl(Long fileId, Integer versionNo) {
        ProjectFileEntity file = requireFile(fileId);
        String key = file.getStorageKey();
        if (versionNo != null && !versionNo.equals(file.getVersionNo())) {
            ProjectFileVersionEntity version = versionMapper.selectByFileAndVersion(fileId, versionNo);
            if (version == null) {
                throw BusinessException.notFound("指定版本不存在");
            }
            key = version.getStorageKey();
        }
        if (key == null) {
            throw BusinessException.conflict("文件缺少存储对象，请联系管理员");
        }
        return storageService.signedUrl(key, DOWNLOAD_TTL, file.getFileName());
    }

    @Override
    public FilePreviewVO previewUrl(Long fileId) {
        ProjectFileEntity file = requireFile(fileId);
        String ext = file.getFileExt() == null ? "" : file.getFileExt();
        FilePreviewVO vo = new FilePreviewVO();

        if (securityValidator.isImage(ext)) {
            vo.setPreviewable(true);
            vo.setConverting(false);
            vo.setUrl(storageService.signedUrl(file.getStorageKey(), DOWNLOAD_TTL, file.getFileName()));
            return vo;
        }
        if ("pdf".equals(ext)) {
            // PDF 浏览器原生可预览，直接给签名地址
            vo.setPreviewable(true);
            vo.setConverting(false);
            vo.setUrl(storageService.signedUrl(file.getStorageKey(), DOWNLOAD_TTL, file.getFileName()));
            return vo;
        }
        if (securityValidator.isOffice(ext)) {
            // Office 预览要求异步转 PDF；本项目尚未接转换服务（LibreOffice/OnlyOffice）
            vo.setPreviewable(false);
            vo.setConverting(true);
            vo.setMessage("Office 预览需异步转 PDF，转换服务未接入，请下载查看");
            return vo;
        }
        vo.setPreviewable(false);
        vo.setConverting(false);
        vo.setMessage("该类型暂不支持在线预览，请下载查看");
        return vo;
    }

    @Override
    public List<FileVersionVO> versions(Long fileId) {
        requireFile(fileId);
        List<ProjectFileVersionEntity> rows = versionMapper.selectByFile(fileId);
        List<FileVersionVO> items = new ArrayList<>(rows.size());
        for (ProjectFileVersionEntity row : rows) {
            FileVersionVO vo = new FileVersionVO();
            BeanUtils.copyProperties(row, vo);
            items.add(vo);
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileVO rollback(Long fileId, Integer versionNo) {
        ProjectFileEntity file = requireFile(fileId);
        ProjectFileVersionEntity version = versionMapper.selectByFileAndVersion(fileId, versionNo);
        if (version == null) {
            throw BusinessException.notFound("指定版本不存在");
        }
        // 回滚只改指针，不新建版本：历史版本本身就是快照，再生成一份会让版本号虚增
        fileMapper.rollbackCurrent(fileId, version.getStorageKey(), version.getFileSize(),
                version.getFileHash(), version.getVersionNo());
        auditLogService.success("FILE_ROLLBACK", "PROJECT_FILE", fileId,
                "回滚文件 " + file.getFileName() + " 到版本 " + versionNo);
        return toVO(fileMapper.selectById(fileId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long fileId) {
        ProjectFileEntity file = requireFile(fileId);
        fileMapper.logicDelete(fileId);
        // 对象存储不立即删：历史版本仍可能引用同一个 key（秒传场景会共享对象）
        auditLogService.success("FILE_DELETE", "PROJECT_FILE", fileId,
                "删除文件 " + file.getFileName());
    }

    // 同目录同名 → 覆盖上传（新版本）；否则新建文件 + 首版本
    private FileVO createOrVersion(Long projectId, Long folderId, String fileName, long fileSize,
                                   String fileHash, String mimeType, String storageKey, String changeNote) {
        Long safeFolderId = folderId == null ? 0L : folderId;
        ProjectFileEntity existing = fileMapper.selectByProjectFolderName(projectId, safeFolderId, fileName);

        if (existing != null) {
            int nextVersion = (existing.getVersionNo() == null ? 1 : existing.getVersionNo()) + 1;
            fileMapper.updateCurrent(existing.getId(), storageKey, fileSize, fileHash,
                    mimeType, nextVersion, currentMemberId());
            insertVersion(existing.getId(), nextVersion, storageKey, fileSize, fileHash, changeNote);
            return toVO(fileMapper.selectById(existing.getId()));
        }

        ProjectFileEntity file = new ProjectFileEntity();
        file.setId(idGenerator.nextId());
        file.setTenantId(UserContext.tenantId());
        file.setProjectId(projectId);
        file.setFolderId(safeFolderId);
        file.setFileName(fileName);
        file.setFileExt(securityValidator.extensionOf(fileName));
        file.setMimeType(mimeType);
        file.setFileSize(fileSize);
        file.setFileHash(fileHash);
        file.setStorageKey(storageKey);
        file.setVersionNo(1);
        file.setUploaderId(currentMemberId());
        file.setStatus("ACTIVE");
        fileMapper.insert(file);
        insertVersion(file.getId(), 1, storageKey, fileSize, fileHash, changeNote);
        return toVO(file);
    }

    private void insertVersion(Long fileId, int versionNo, String storageKey, long fileSize,
                               String fileHash, String changeNote) {
        ProjectFileVersionEntity version = new ProjectFileVersionEntity();
        version.setId(idGenerator.nextId());
        version.setTenantId(UserContext.tenantId());
        version.setFileId(fileId);
        version.setVersionNo(versionNo);
        version.setStorageKey(storageKey);
        version.setFileSize(fileSize);
        version.setFileHash(fileHash);
        version.setUploaderId(currentMemberId());
        version.setChangeNote(changeNote);
        versionMapper.insert(version);
    }

    // key 必须落在当前租户 + 当前项目下，防止有人拿别的项目的 key 来落库
    private void verifyOwnership(Long projectId, String storageKey) {
        String expectedPrefix = "tenant/" + UserContext.tenantId() + "/project/" + projectId + "/";
        if (!storageKey.startsWith(expectedPrefix)) {
            throw BusinessException.forbidden("存储 key 不属于当前项目");
        }
    }

    // 魔数校验：读文件头 16 字节，与扩展名期望比对
    private void verifyMagic(String fileName, String storageKey) {
        try {
            byte[] content = storageService.get(storageKey);
            byte[] head = content.length > 16 ? Arrays.copyOf(content, 16) : content;
            securityValidator.assertMagicMatches(fileName, head);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // 对象还没上传完或存储不可用：让前端稍后重试，不要落一条空记录
            log.warn("读取对象头失败 key={} err={}", storageKey, e.getMessage());
            throw BusinessException.conflict("文件尚未上传完成，请稍后重试");
        }
    }

    private ProjectFileEntity requireFile(Long fileId) {
        ProjectFileEntity file = fileMapper.selectById(fileId);
        if (file == null) {
            throw BusinessException.notFound("文件不存在");
        }
        return file;
    }

    private Long currentMemberId() {
        return UserContext.tenantMemberId();
    }

    private FileVO toVO(ProjectFileEntity entity) {
        FileVO vo = new FileVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
