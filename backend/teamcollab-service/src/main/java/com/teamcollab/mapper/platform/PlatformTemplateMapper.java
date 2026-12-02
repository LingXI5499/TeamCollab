package com.teamcollab.mapper.platform;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectTemplateEntity;
import com.teamcollab.pojo.vo.PlatformTemplateVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 平台模板版本数据访问：平台级表，不参与租户隔离
public interface PlatformTemplateMapper extends BaseMapper<ProjectTemplateEntity> {

    long countTemplates(@Param("keyword") String keyword, @Param("publishStatus") String publishStatus);

    List<PlatformTemplateVO> selectTemplatePage(@Param("keyword") String keyword,
                                                @Param("publishStatus") String publishStatus,
                                                @Param("offset") int offset,
                                                @Param("size") int size);

    PlatformTemplateVO selectTemplateDetail(@Param("id") Long id);

    Integer selectMaxVersion(@Param("tmplCode") String tmplCode);

    int offlinePublished(@Param("tmplCode") String tmplCode);
}
