package com.teamcollab.mapper.doc;

import com.teamcollab.pojo.entity.ProjectDocCommentEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 文档行内评论数据访问。锚定到块，解决后折叠不删除。
public interface ProjectDocCommentMapper {

    int insert(ProjectDocCommentEntity comment);

    List<ProjectDocCommentEntity> selectByDoc(@Param("docId") Long docId);

    ProjectDocCommentEntity selectById(@Param("id") Long id);

    // 标记解决 / 重新打开
    int updateResolved(@Param("id") Long id,
                       @Param("resolved") int resolved,
                       @Param("resolvedBy") Long resolvedBy);

    int countOpen(@Param("docId") Long docId);
}
