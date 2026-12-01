package com.teamcollab.service.taskmodule;

import com.teamcollab.dto.TaskDependencyCreateDTO;
import com.teamcollab.vo.GanttVO;
import com.teamcollab.vo.TaskDependencyVO;

import java.util.List;

// 任务依赖与甘特数据
public interface TaskDependencyService {

    // 添加前置任务，服务层 DFS 检测多跳成环
    TaskDependencyVO add(Long taskId, TaskDependencyCreateDTO dto);

    // 移除依赖
    void remove(Long taskId, Long dependencyId);

    // 某任务的全部前置依赖
    List<TaskDependencyVO> listByTask(Long taskId);

    // 项目甘特：任务节点 + 依赖边 + 关键路径
    GanttVO gantt(Long projectId);
}
