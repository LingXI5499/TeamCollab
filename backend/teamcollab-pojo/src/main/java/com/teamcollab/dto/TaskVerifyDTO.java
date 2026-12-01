package com.teamcollab.dto;

import lombok.Data;

// 任务验收通过
@Data
public class TaskVerifyDTO {

    // PASS 通过；保留字段便于扩展
    private String result;

    private Integer version;
}
