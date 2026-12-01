package com.teamcollab.dto;

import lombok.Data;

import java.util.List;

// 提交任务待验收：勾选完成条件
@Data
public class TaskSubmitDTO {

    private List<Long> conditionIds;

    private Integer version;
}
