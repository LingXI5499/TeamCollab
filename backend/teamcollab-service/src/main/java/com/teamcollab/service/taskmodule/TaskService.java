package com.teamcollab.service.taskmodule;

import com.teamcollab.dto.TaskAssignDTO;
import com.teamcollab.dto.TaskCreateDTO;
import com.teamcollab.dto.TaskReasonDTO;
import com.teamcollab.dto.TaskStatusDTO;
import com.teamcollab.dto.TaskSubmitDTO;
import com.teamcollab.dto.TaskUpdateDTO;
import com.teamcollab.dto.TaskVerifyDTO;
import com.teamcollab.vo.TaskBoardVO;
import com.teamcollab.vo.TaskDetailVO;
import com.teamcollab.vo.TaskVO;

import java.util.List;

// 任务主流程：创建、编辑、改派、状态机流转与多维度列表
public interface TaskService {

    // 创建任务：至少 1 条必选完成条件，验收人按项目策略计算
    TaskDetailVO create(TaskCreateDTO dto);

    // 任务详情：条件 + 事件时间线 + 协作者
    TaskDetailVO detail(Long id);

    // 修改任务内容，条件整体覆盖
    TaskDetailVO update(Long id, TaskUpdateDTO dto);

    // 成员只改自己的任务完成状态
    TaskDetailVO updateStatus(Long id, TaskStatusDTO dto);

    // BOSS 删除任务
    void delete(Long id);

    // 改派负责人，同时按项目策略重算验收人
    TaskDetailVO assign(Long id, TaskAssignDTO dto);

    // TODO / REOPENED -> DOING
    TaskDetailVO start(Long id);

    // DOING -> SUBMITTED，校验必选完成条件
    TaskDetailVO submit(Long id, TaskSubmitDTO dto);

    // SUBMITTED -> DONE，验收通过
    TaskDetailVO verify(Long id, TaskVerifyDTO dto);

    // SUBMITTED -> REJECTED，退回原因必填
    TaskDetailVO reject(Long id, TaskReasonDTO dto);

    // REJECTED -> REOPENED，重置完成条件
    TaskDetailVO reopen(Long id);

    // TODO / DOING -> BLOCKED，阻塞原因必填
    TaskDetailVO block(Long id, TaskReasonDTO dto);

    // BLOCKED -> 阻塞前状态
    TaskDetailVO unblock(Long id);

    // 我的任务（跨项目）
    List<TaskVO> listMyTasks(String status, Boolean overdue, Long cursorId, Integer limit);

    // 待我验收
    List<TaskVO> listVerifierTasks(Long cursorId, Integer limit);

    // 项目任务看板
    List<TaskVO> listProjectTasks(Long projectId, String status, Long phaseId, Long cursorId, Integer limit);

    // 当前身份的任务看板：BOSS 全租户，成员仅自己
    TaskBoardVO board();

    // BOSS 全租户任务列表：跨项目、跨成员，用于“全部项目”看板
    List<TaskVO> listAllTasks(Integer limit);

    // 逾期任务
    List<TaskVO> listOverdueTasks(Long assigneeId, Long projectId, Integer limit);
}
