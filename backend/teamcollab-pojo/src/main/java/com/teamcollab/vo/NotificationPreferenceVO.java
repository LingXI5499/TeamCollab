package com.teamcollab.vo;

import lombok.Data;

// 通知偏好出参。
// IN_APP 恒为 1（不可退订），前端应把它渲染为禁用开关。
@Data
public class NotificationPreferenceVO {

    private String scene;

    private String channel;

    private Integer enabled;

    // 该渠道是否允许退订，false 表示前端应置灰
    private Boolean unsubscribable;
}
