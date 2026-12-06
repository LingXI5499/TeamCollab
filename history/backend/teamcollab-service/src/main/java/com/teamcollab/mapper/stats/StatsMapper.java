package com.teamcollab.mapper.stats;

import com.teamcollab.vo.MemberLoadVO;
import com.teamcollab.vo.OverdueTaskVO;
import com.teamcollab.vo.ProjectOverviewVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// 统计与工作台：只读聚合，不继承 BaseMapper
public interface StatsMapper {

    ProjectOverviewVO selectProjectOverview(@Param("projectId") Long projectId);

    List<MemberLoadVO> selectMemberLoads(@Param("projectId") Long projectId,
                                         @Param("weekStart") LocalDate weekStart);

    // 完成率趋势：按天聚合
    List<Map<String, Object>> selectCompletionTrend(@Param("projectId") Long projectId,
                                                    @Param("from") LocalDate from,
                                                    @Param("to") LocalDate to);

    // 延期分布：按延期次数分桶
    List<Map<String, Object>> selectDelayDistribution(@Param("projectId") Long projectId);

    List<OverdueTaskVO> selectOverdueByProject(@Param("projectId") Long projectId,
                                               @Param("today") LocalDate today);
}
