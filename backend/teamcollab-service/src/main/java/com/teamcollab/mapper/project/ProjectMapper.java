package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectEntity;
import com.teamcollab.vo.ProjectVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目数据访问
public interface ProjectMapper extends BaseMapper<ProjectEntity> {

    // 游标分页：WHERE id < cursorId，翻页耗时与页码无关
    List<ProjectVO> selectProjectPage(@Param("cursorId") Long cursorId,
                                     @Param("keyword") String keyword,
                                     @Param("status") String status,
                                     @Param("memberId") Long memberId,
                                     @Param("limit") int limit);

    ProjectVO selectProjectDetail(@Param("id") Long id);

    // 成员负责的项目数：移除成员前校验是否需要先转派
    Long countByOwner(@Param("memberId") Long memberId);
}
