package com.teamcollab.mapper.doc;

import com.teamcollab.pojo.entity.ProjectDocVersionEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 文档历史版本数据访问。只有"发布"会写这张表，草稿不写。
public interface ProjectDocVersionMapper {

    int insert(ProjectDocVersionEntity version);

    ProjectDocVersionEntity selectByDocAndVersion(@Param("docId") Long docId,
                                                  @Param("versionNo") Integer versionNo);

    // 版本列表：不取 content_json（可能很大），diff 用 content_md
    List<ProjectDocVersionEntity> selectList(@Param("docId") Long docId, @Param("limit") int limit);

    Integer selectMaxVersion(@Param("docId") Long docId);
}
