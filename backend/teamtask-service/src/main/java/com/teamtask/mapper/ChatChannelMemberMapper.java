package com.teamtask.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamtask.pojo.entity.ChatChannelMember;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatChannelMemberMapper extends BaseMapper<ChatChannelMember> {
}
