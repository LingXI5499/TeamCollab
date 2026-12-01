package com.teamcollab.mapper.plan;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.PlanItemEntity;
import com.teamcollab.vo.PlanItemVO;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

// 计划条目：任务与周/日计划的边
public interface PlanItemMapper extends BaseMapper<PlanItemEntity> {

    List<PlanItemVO> selectByPlan(@Param("planLevel") String planLevel,
                                  @Param("planId") Long planId);

    // 计划条目工时合计，用于校验不超过计划工时
    BigDecimal sumPlannedHours(@Param("planLevel") String planLevel,
                               @Param("planId") Long planId);

    int deleteByPlanAndTask(@Param("planLevel") String planLevel,
                            @Param("planId") Long planId,
                            @Param("taskId") Long taskId);
}
