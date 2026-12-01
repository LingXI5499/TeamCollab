package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectApplyMemberEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目申请预招募成员
public interface ProjectApplyMemberMapper extends BaseMapper<ProjectApplyMemberEntity> {

    List<ProjectApplyMemberEntity> selectByApplyId(@Param("applyId") Long applyId);
}
