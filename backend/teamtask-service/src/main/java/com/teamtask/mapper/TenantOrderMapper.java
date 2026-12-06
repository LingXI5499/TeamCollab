package com.teamtask.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamtask.pojo.entity.TenantOrder;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TenantOrderMapper extends BaseMapper<TenantOrder> {
}
