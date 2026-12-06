package com.teamcollab.service.taskmodule;

import com.teamcollab.dto.TaskDelayApplyDTO;
import com.teamcollab.vo.TaskDelayApplyVO;

import java.util.List;

// 任务延期申请：申请、查询、审批通过/驳回
public interface TaskDelayService {

    // 发起延期申请：单次≤7 天、累计≤2 次、逾期需补救计划
    TaskDelayApplyVO apply(Long taskId, TaskDelayApplyDTO dto);

    // 某任务的延期申请历史
    List<TaskDelayApplyVO> list(Long taskId);

    // 审批通过：同一事务内改 task.due_date 并写事件
    void approve(Long applyId);

    // 驳回
    void reject(Long applyId, String rejectReason);
}
