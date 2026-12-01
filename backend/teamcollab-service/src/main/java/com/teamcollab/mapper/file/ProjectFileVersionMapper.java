package com.teamcollab.mapper.file;

import com.teamcollab.pojo.entity.ProjectFileVersionEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 文件历史版本数据访问。(file_id, version_no) 唯一。
public interface ProjectFileVersionMapper {

    int insert(ProjectFileVersionEntity version);

    List<ProjectFileVersionEntity> selectByFile(@Param("fileId") Long fileId);

    ProjectFileVersionEntity selectByFileAndVersion(@Param("fileId") Long fileId,
                                                    @Param("versionNo") Integer versionNo);

    Integer selectMaxVersion(@Param("fileId") Long fileId);
}
