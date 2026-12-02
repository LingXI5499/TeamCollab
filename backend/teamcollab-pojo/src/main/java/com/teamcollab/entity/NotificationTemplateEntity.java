package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 通知模板。对应 notification_template。
// 文案只在这里维护，代码里不拼字符串；(template_code, channel) 唯一。
@Data
@TableName("notification_template")
public class NotificationTemplateEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String templateCode;

    private String templateName;

    // 业务场景，与通知偏好的 scene 对应
    private String scene;

    // IN_APP / EMAIL / SMS
    private String channel;

    // 标题模板，支持 ${var}
    private String titleTpl;

    // 正文模板，支持 ${var}
    private String contentTpl;

    // 变量说明，给运营看
    private String variablesJson;

    // 1 启用 0 停用；停用后新消息不再使用，历史消息不受影响
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
