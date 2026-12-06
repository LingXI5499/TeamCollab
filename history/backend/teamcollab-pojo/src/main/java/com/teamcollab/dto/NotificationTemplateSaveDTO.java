package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 通知模板保存入参（超管维护文案）。
// 模板编码 + 渠道唯一：同一模板在每个渠道各一条。
@Data
public class NotificationTemplateSaveDTO {

    @NotBlank(message = "模板编码不能为空")
    @Size(max = 64, message = "模板编码不能超过 64 字符")
    private String templateCode;

    @NotBlank(message = "模板名称不能为空")
    @Size(max = 128, message = "模板名称不能超过 128 字符")
    private String templateName;

    @NotBlank(message = "业务场景不能为空")
    private String scene;

    // IN_APP / EMAIL / SMS
    @NotBlank(message = "渠道不能为空")
    private String channel;

    @NotBlank(message = "标题模板不能为空")
    @Size(max = 255, message = "标题模板不能超过 255 字符")
    private String titleTpl;

    @NotBlank(message = "正文模板不能为空")
    private String contentTpl;

    private String variablesJson;

    // 1 启用 0 停用
    private Integer status;
}
