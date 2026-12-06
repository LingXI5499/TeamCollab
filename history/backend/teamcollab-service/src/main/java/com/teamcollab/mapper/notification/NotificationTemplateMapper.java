package com.teamcollab.mapper.notification;

import com.teamcollab.pojo.entity.NotificationTemplateEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 通知模板数据访问。SQL 见 resources/mapper/notification/NotificationTemplateMapper.xml。
// template 无 tenant_id，属平台级表，已在 ignore-tables 中声明。
public interface NotificationTemplateMapper {

    // 精确取某渠道模板
    NotificationTemplateEntity selectByCodeAndChannel(@Param("templateCode") String templateCode,
                                                      @Param("channel") String channel);

    // 按编码取一条可用模板：优先站内信，其次邮件、短信
    NotificationTemplateEntity selectPreferredByCode(@Param("templateCode") String templateCode);

    List<NotificationTemplateEntity> selectList(@Param("scene") String scene,
                                                @Param("status") Integer status);

    NotificationTemplateEntity selectById(@Param("id") Long id);

    int insert(NotificationTemplateEntity template);

    int update(NotificationTemplateEntity template);
}
