package com.teamcollab.service.taskmodule.impl;

import com.teamcollab.dto.TaskCreateDTO;
import com.teamcollab.dto.TaskSubmitDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.project.ProjectMapper;
import com.teamcollab.mapper.project.ProjectMemberMapper;
import com.teamcollab.mapper.project.ProjectMemberRoleMapper;
import com.teamcollab.mapper.project.ProjectPhaseMapper;
import com.teamcollab.mapper.project.ProjectRoleMapper;
import com.teamcollab.mapper.taskmodule.TaskCollaboratorMapper;
import com.teamcollab.mapper.taskmodule.TaskConditionMapper;
import com.teamcollab.mapper.taskmodule.TaskEventMapper;
import com.teamcollab.mapper.taskmodule.TaskMapper;
import com.teamcollab.mapper.tenant.TenantMemberMapper;
import com.teamcollab.pojo.entity.TaskConditionEntity;
import com.teamcollab.pojo.entity.TaskEntity;
import com.teamcollab.service.outbox.OutboxService;
import com.teamcollab.utils.IdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// 任务状态机与必选完成条件的单元测试：不启动 Spring，只锁行为
class TaskStateMachineTest {

    private TaskMapper taskMapper;
    private TaskConditionMapper taskConditionMapper;
    private TaskServiceImpl taskService;

    @BeforeEach
    void setUp() {
        taskMapper = mock(TaskMapper.class);
        taskConditionMapper = mock(TaskConditionMapper.class);
        taskService = new TaskServiceImpl(
                taskMapper,
                taskConditionMapper,
                mock(TaskCollaboratorMapper.class),
                mock(TaskEventMapper.class),
                mock(ProjectMapper.class),
                mock(ProjectPhaseMapper.class),
                mock(ProjectMemberMapper.class),
                mock(ProjectMemberRoleMapper.class),
                mock(ProjectRoleMapper.class),
                mock(TenantMemberMapper.class),
                mock(IdGenerator.class),
                mock(OutboxService.class));
    }

    @Test
    @DisplayName("必选完成条件未勾选时提交被拒，并指出缺哪一条")
    void submitWithMissingRequiredConditionRejected() {
        Long taskId = 96L;
        TaskEntity task = new TaskEntity();
        task.setId(taskId);
        task.setStatus("DOING");
        task.setProjectId(1L);
        when(taskMapper.selectById(taskId)).thenReturn(task);

        TaskConditionEntity condition = new TaskConditionEntity();
        condition.setId(221L);
        condition.setRequired(1);
        condition.setContent("上传联调报告");
        when(taskConditionMapper.selectByTaskId(taskId)).thenReturn(List.of(condition));

        TaskSubmitDTO dto = new TaskSubmitDTO();
        dto.setConditionIds(List.of());
        dto.setVersion(3);

        BusinessException ex = assertThrows(BusinessException.class, () -> taskService.submit(taskId, dto));
        assertTrue(ex.getMessage().contains("上传联调报告"), ex.getMessage());
    }

    @Test
    @DisplayName("非 DOING 状态不能提交")
    void submitFromTodoRejected() {
        Long taskId = 97L;
        TaskEntity task = new TaskEntity();
        task.setId(taskId);
        task.setStatus("TODO");
        when(taskMapper.selectById(taskId)).thenReturn(task);

        TaskSubmitDTO dto = new TaskSubmitDTO();
        dto.setConditionIds(List.of());
        dto.setVersion(0);

        assertThrows(BusinessException.class, () -> taskService.submit(taskId, dto));
    }

    @Test
    @DisplayName("跳步状态流转被拒：SUBMITTED 不能直接 start")
    void illegalTransitionRejected() {
        Long taskId = 98L;
        TaskEntity task = new TaskEntity();
        task.setId(taskId);
        task.setStatus("SUBMITTED");
        when(taskMapper.selectById(taskId)).thenReturn(task);

        BusinessException ex = assertThrows(BusinessException.class, () -> taskService.start(taskId));
        assertTrue(ex.getMessage().contains("非法状态流转"), ex.getMessage());
    }
}
