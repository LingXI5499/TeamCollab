package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

// 甘特图数据：任务节点 + 依赖边 + 关键路径
@Data
public class GanttVO {

    private List<GanttTaskVO> tasks;
    private List<TaskDependencyVO> dependencies;
    private List<Long> criticalPath;

    @Data
    public static class GanttTaskVO {
        private Long id;
        private String title;
        private LocalDate startDate;
        private LocalDate endDate;
        private String status;
        private Long assigneeId;
    }
}
