package com.teamtask.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamtask.pojo.entity.Project;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProjectMapper extends BaseMapper<Project> {
}
