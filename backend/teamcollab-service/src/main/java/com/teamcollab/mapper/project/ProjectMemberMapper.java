package com.teamcollab.mapper.project;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.ProjectMemberEntity;
import com.teamcollab.vo.ProjectMemberVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 项目成员数据访问
public interface ProjectMemberMapper extends BaseMapper<ProjectMemberEntity> {

    List<ProjectMemberVO> selectProjectMembers(@Param("projectId") Long projectId);

    // 单个成员的在册记录，用于任务负责人/验收人校验
    ProjectMemberEntity selectMember(@Param("projectId") Long projectId,
                                     @Param("memberId") Long memberId);

    // 成员在其参与的所有项目里的记录，移除团队成员时统一置 LEFT
    List<ProjectMemberEntity> selectByMember(@Param("memberId") Long memberId);
}
