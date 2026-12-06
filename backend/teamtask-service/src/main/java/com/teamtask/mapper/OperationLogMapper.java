package com.teamtask.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamtask.pojo.entity.OperationLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLog> {
}
