package com.teamcollab.mapper.plan;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.DailyPlanEntity;
import com.teamcollab.vo.DailyPlanVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

// 日计划数据访问
public interface DailyPlanMapper extends BaseMapper<DailyPlanEntity> {

    List<DailyPlanVO> selectDailyPlans(@Param("memberId") Long memberId,
                                       @Param("from") LocalDate from,
                                       @Param("to") LocalDate to);

    DailyPlanVO selectDailyPlan(@Param("id") Long id);

    DailyPlanEntity selectByMemberAndDate(@Param("memberId") Long memberId,
                                          @Param("planDate") LocalDate planDate);

    // 提交/解锁都带版本，避免并发覆盖
    int updateDailyPlan(DailyPlanEntity plan);
}
