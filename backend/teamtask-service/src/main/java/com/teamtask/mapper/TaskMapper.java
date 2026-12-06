package com.teamtask.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamtask.pojo.entity.Task;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    @Update("UPDATE task SET status = 'OVERDUE' " +
            "WHERE status IN ('NOT_STARTED', 'IN_PROGRESS') AND due_date IS NOT NULL AND due_date < CURDATE()")
    int markOverdue();
}
