package com.teamcollab.mapper.doc;

import com.teamcollab.pojo.entity.ProjectDocEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 协作文档数据访问。SQL 见 resources/mapper/doc/ProjectDocMapper.xml。
// 所有查询带 project_id 或 id，命中 uk_doc_title / idx_project_status。
public interface ProjectDocMapper {

    int insert(ProjectDocEntity doc);

    // 租户域按主键查（带租户隔离）
    ProjectDocEntity selectById(@Param("id") Long id);

    // 文档树：只取标题所需的字段由调用方裁剪，这里按项目拉全量轻字段
    List<ProjectDocEntity> selectTreeByProject(@Param("projectId") Long projectId);

    // 保存草稿：带 version 乐观锁，返回 0 表示被别人改过
    int updateDraft(@Param("id") Long id,
                    @Param("contentJson") String contentJson,
                    @Param("contentMd") String contentMd,
                    @Param("contentHtml") String contentHtml,
                    @Param("editorId") Long editorId,
                    @Param("version") int version);

    // 仅更新派生字段（检索同步用，不动正文与版本）
    int updateDerived(@Param("id") Long id,
                      @Param("contentMd") String contentMd,
                      @Param("contentHtml") String contentHtml);

    // 发布：状态置 PUBLISHED，version_no + 1
    int publish(@Param("id") Long id,
                @Param("title") String title,
                @Param("contentJson") String contentJson,
                @Param("contentMd") String contentMd,
                @Param("contentHtml") String contentHtml,
                @Param("editorId") Long editorId,
                @Param("expectVersion") int expectVersion);

    // 标题重名校验（uk_doc_title 的友好提示，真正的兜底是唯一键）
    int countByTitle(@Param("projectId") Long projectId,
                     @Param("parentId") Long parentId,
                     @Param("title") String title,
                     @Param("excludeId") Long excludeId);

    // 全文检索：先按 project_id 过滤，再匹配标题与派生正文
    List<ProjectDocEntity> search(@Param("projectId") Long projectId,
                                  @Param("keyword") String keyword,
                                  @Param("limit") int limit);

    int logicDelete(@Param("id") Long id);
}
