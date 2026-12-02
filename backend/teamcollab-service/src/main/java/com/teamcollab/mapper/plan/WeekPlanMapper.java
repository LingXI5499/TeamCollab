package com.teamcollab.mapper.plan;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.WeekPlanEntity;
import com.teamcollab.vo.WeekPlanVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

// 周计划数据访问（工作台主线）
public interface WeekPlanMapper extends BaseMapper<WeekPlanEntity> {

    List<WeekPlanVO> selectWeekPlans(@Param("projectId") Long projectId,
                                     @Param("memberId") Long memberId,
                                     @Param("weekStart") LocalDate weekStart);

    WeekPlanVO selectWeekPlan(@Param("id") Long id);

    // 成员 × 项目 × 周 唯一
    WeekPlanEntity selectByUnique(@Param("memberId") Long memberId,
                                  @Param("projectId") Long projectId,
                                  @Param("weekStart") LocalDate weekStart);

    // 发布只改状态，用显式版本条件避免 BaseMapper 乐观锁参数缺失
    int publishWeek(@Param("id") Long id, @Param("version") Integer version);
}
