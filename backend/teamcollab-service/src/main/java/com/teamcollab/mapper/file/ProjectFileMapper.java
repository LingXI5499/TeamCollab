package com.teamcollab.mapper.file;

import com.teamcollab.pojo.entity.ProjectFileEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目文件数据访问。
// 同目录不重名由 uk_file_name(project_id, folder_id, file_name) 兜底；
// 秒传靠 idx_hash(project_id, file_hash) 找同项目内的相同内容。
public interface ProjectFileMapper {

    int insert(ProjectFileEntity file);

    ProjectFileEntity selectById(@Param("id") Long id);

    // 同目录同名文件：命中即"覆盖上传"，走新版本而不是新建
    ProjectFileEntity selectByProjectFolderName(@Param("projectId") Long projectId,
                                                @Param("folderId") Long folderId,
                                                @Param("fileName") String fileName);

    // 秒传：同项目内同哈希的文件直接复用对象存储
    ProjectFileEntity selectByProjectAndHash(@Param("projectId") Long projectId,
                                             @Param("fileHash") String fileHash);

    List<ProjectFileEntity> selectByFolder(@Param("projectId") Long projectId,
                                           @Param("folderId") Long folderId);

    // 覆盖上传：更新当前版本指针
    int updateCurrent(@Param("id") Long id,
                      @Param("storageKey") String storageKey,
                      @Param("fileSize") long fileSize,
                      @Param("fileHash") String fileHash,
                      @Param("mimeType") String mimeType,
                      @Param("versionNo") int versionNo,
                      @Param("uploaderId") Long uploaderId);

    // 回滚到历史版本：只改指针，不新建版本
    int rollbackCurrent(@Param("id") Long id,
                        @Param("storageKey") String storageKey,
                        @Param("fileSize") long fileSize,
                        @Param("fileHash") String fileHash,
                        @Param("versionNo") int versionNo);

    int logicDelete(@Param("id") Long id);

    int countByFolder(@Param("projectId") Long projectId, @Param("folderId") Long folderId);
}
