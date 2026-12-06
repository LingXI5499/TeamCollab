package com.teamcollab.service.stats;

import com.teamcollab.vo.MemberLoadVO;
import com.teamcollab.vo.OverdueTaskVO;
import com.teamcollab.vo.ProjectOverviewVO;
import com.teamcollab.vo.WorkbenchVO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// 统计与工作台：只读聚合，不写数据
public interface StatsService {

    // 我的工作台：本周计划 + 今日安排 + 待验收 + 逾期
    WorkbenchVO workbench();

    // 项目概览：进度 / 阶段 / 任务 / 成员
    ProjectOverviewVO projectOverview(Long projectId);

    // 成员负载（周计划统计）
    List<MemberLoadVO> memberLoad(Long projectId, LocalDate weekStart);

    // 逾期任务清单
    List<OverdueTaskVO> overdue(Long projectId);

    // 完成率趋势：按天聚合
    List<Map<String, Object>> completionTrend(Long projectId, LocalDate from, LocalDate to);

    // 延期分布：按延期次数分桶
    List<Map<String, Object>> delayDistribution(Long projectId);
}
