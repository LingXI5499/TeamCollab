package com.teamcollab.vo;

import lombok.Data;

import java.util.List;

// 任务看板：BOSS 看全租户，成员只看自己的
@Data
public class TaskBoardVO {

    private int total;
    private int todo;
    private int doing;
    private int done;
    private int overdue;
    private List<TaskVO> tasks;
}
