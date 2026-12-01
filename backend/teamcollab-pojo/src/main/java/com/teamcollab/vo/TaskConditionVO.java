package com.teamcollab.vo;

import lombok.Data;

// 任务完成条件
@Data
public class TaskConditionVO {

    private Long id;
    private String content;
    private Integer required;
    private Integer checked;
    private Integer sortNo;
}
