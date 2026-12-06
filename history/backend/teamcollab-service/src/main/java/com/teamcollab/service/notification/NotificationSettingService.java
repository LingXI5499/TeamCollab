package com.teamcollab.service.notification;

import com.teamcollab.dto.NotificationPreferenceUpdateDTO;
import com.teamcollab.dto.NotificationTemplateSaveDTO;
import com.teamcollab.vo.NotificationPreferenceVO;
import com.teamcollab.vo.NotificationTemplateVO;

import java.util.List;

// 通知模板与偏好服务。
// 模板：文案的唯一来源，停用后新消息不再使用，历史消息不受影响。
// 偏好：按「成员 × 场景 × 渠道」控制；站内信不可退订（钱相关的通知必须送达）。
public interface NotificationSettingService {

    List<NotificationTemplateVO> listTemplates(String scene, Integer status);

    NotificationTemplateVO createTemplate(NotificationTemplateSaveDTO dto);

    NotificationTemplateVO updateTemplate(Long id, NotificationTemplateSaveDTO dto);

    // 我的偏好：库里没有记录时返回默认（全部开启），前端不必自己补默认值
    List<NotificationPreferenceVO> myPreferences();

    void updateMyPreferences(NotificationPreferenceUpdateDTO dto);
}
