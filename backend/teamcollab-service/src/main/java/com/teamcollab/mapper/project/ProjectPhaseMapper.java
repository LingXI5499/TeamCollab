package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectPhaseEntity;
import com.teamcollab.vo.PhaseVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目阶段数据访问
public interface ProjectPhaseMapper extends BaseMapper<ProjectPhaseEntity> {

    List<PhaseVO> selectPhaseList(@Param("projectId") Long projectId);
}
