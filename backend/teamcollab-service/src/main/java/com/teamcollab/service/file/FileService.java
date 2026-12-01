package com.teamcollab.service.file;

import com.teamcollab.dto.FileCheckHashDTO;
import com.teamcollab.dto.FileUploadConfirmDTO;
import com.teamcollab.dto.FolderCreateDTO;
import com.teamcollab.vo.FileCheckResultVO;
import com.teamcollab.vo.FilePreviewVO;
import com.teamcollab.vo.FileVO;
import com.teamcollab.vo.FileVersionVO;
import com.teamcollab.vo.FolderVO;
import com.teamcollab.vo.UploadTicketVO;

import java.util.List;

// 项目文件服务（上传制品，不是协作文档）。
// 四条硬约束：
//   1) 二进制不经过应用服务器：只签预签名凭证，前端直传对象存储
//   2) 库里只存 storage_key，下载统一走签名 URL
//   3) 同目录不重名：重名走"覆盖上传 → 新版本"，不新建记录
//   4) 扩展名白名单 + MIME 魔数双重校验，伪装扩展名直接拒
public interface FileService {

    // 目录树（扁平返回，带 parentId）
    List<FolderVO> folders(Long projectId);

    FolderVO createFolder(Long projectId, FolderCreateDTO dto);

    // 目录下文件；folderId=0 为根目录
    List<FileVO> files(Long projectId, Long folderId);

    // 秒传预检：同项目同哈希命中时直接建记录
    FileCheckResultVO checkHash(Long projectId, FileCheckHashDTO dto);

    // 取直传凭证（大文件分片也走这里，由前端按 part 拆分 PUT）
    UploadTicketVO uploadTicket(Long projectId, Long folderId, String fileName, Long fileSize);

    // 上传确认：落元数据 + 生成新版本
    FileVO confirmUpload(Long projectId, FileUploadConfirmDTO dto);

    // 下载：versionNo 为空取当前版本，否则取历史版本
    String downloadUrl(Long fileId, Integer versionNo);

    // 预览：图片直出，Office 需转 PDF（当前返回 converting）
    FilePreviewVO previewUrl(Long fileId);

    List<FileVersionVO> versions(Long fileId);

    // 回滚到历史版本：只改当前指针，不新建版本
    FileVO rollback(Long fileId, Integer versionNo);

    // 逻辑删除，历史版本保留
    void delete(Long fileId);
}
