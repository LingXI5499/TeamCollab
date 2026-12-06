package com.teamcollab.mapper.taskmodule;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamcollab.pojo.entity.TaskEntity;
import com.teamcollab.vo.GanttVO;
import com.teamcollab.vo.TaskDetailVO;
import com.teamcollab.vo.TaskVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

// 任务数据访问：三类高频列表各自命中专属索引
public interface TaskMapper extends BaseMapper<TaskEntity> {

    // 我的任务：idx_assignee_status
    List<TaskVO> selectMyTasks(@Param("assigneeId") Long assigneeId,
                               @Param("status") String status,
                               @Param("overdue") boolean overdue,
                               @Param("today") LocalDate today,
                               @Param("cursorId") Long cursorId,
                               @Param("limit") int limit);

    // 待我验收：idx_verifier_status
    List<TaskVO> selectVerifierTasks(@Param("verifierId") Long verifierId,
                                     @Param("cursorId") Long cursorId,
                                     @Param("limit") int limit);

    // 项目任务看板：idx_project_status_due
    List<TaskVO> selectProjectTasks(@Param("projectId") Long projectId,
                                    @Param("status") String status,
                                    @Param("assigneeId") Long assigneeId,
                                    @Param("cursorId") Long cursorId,
                                    @Param("limit") int limit);

    // 任务看板：按租户取任务，assigneeId 为空表示 BOSS 看全部
    List<TaskVO> selectBoardTasks(@Param("assigneeId") Long assigneeId,
                                  @Param("limit") int limit);

    TaskDetailVO selectTaskDetail(@Param("id") Long id);

    // 逾期任务：idx_assignee_status / idx_tenant_due
    List<TaskVO> selectOverdueTasks(@Param("assigneeId") Long assigneeId,
                                    @Param("projectId") Long projectId,
                                    @Param("today") LocalDate today,
                                    @Param("limit") int limit);

    List<GanttVO.GanttTaskVO> selectGanttTasks(@Param("projectId") Long projectId);

    // 统一的带版本更新：影响行数为 0 即乐观锁冲突
    int updateTask(TaskEntity task);

    // 生成任务编号时取当前租户最大编号，包含已软删除任务，避免复用编号撞唯一键
    @InterceptorIgnore(tenantLine = "true")
    String selectMaxTaskNo(@Param("tenantId") Long tenantId, @Param("prefix") String prefix);
}
