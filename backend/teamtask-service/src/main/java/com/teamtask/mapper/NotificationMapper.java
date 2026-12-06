package com.teamtask.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.teamtask.pojo.entity.Notification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {

    @Update("UPDATE notification SET is_read = 1 WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND is_read = 0")
    int markAllRead(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
}
