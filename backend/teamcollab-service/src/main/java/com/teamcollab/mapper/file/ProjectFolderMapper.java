package com.teamcollab.mapper.file;

import com.teamcollab.pojo.entity.ProjectFolderEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目目录数据访问。
public interface ProjectFolderMapper {

    int insert(ProjectFolderEntity folder);

    ProjectFolderEntity selectById(@Param("id") Long id);

    // 整棵目录树一次取回：目录数量远小于文件，一次拉完比逐层请求快得多
    List<ProjectFolderEntity> selectByProject(@Param("projectId") Long projectId);

    int countByName(@Param("projectId") Long projectId,
                    @Param("parentId") Long parentId,
                    @Param("folderName") String folderName,
                    @Param("excludeId") Long excludeId);

    int logicDelete(@Param("id") Long id);
}
