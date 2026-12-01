package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectApplyEntity;
import com.teamcollab.vo.ProjectApplyVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目申请数据访问
public interface ProjectApplyMapper extends BaseMapper<ProjectApplyEntity> {

    List<ProjectApplyVO> selectApplyList(@Param("status") String status);
}
