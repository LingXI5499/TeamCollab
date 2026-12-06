package com.teamtask.pojo.vo;

import com.teamtask.pojo.entity.Task;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class KanbanVO {
    private String scope;
    private LocalDate startDate;
    private LocalDate endDate;
    private long total;
    private long done;
    private long overdue;
    private List<Column> columns;

    @Data
    public static class Column {
        private String status;
        private String label;
        private long count;
        private List<Task> tasks;
    }
}
