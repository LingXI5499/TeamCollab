package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 平台模板保存入参：只允许改草稿版本的名称、阶段骨架与变更说明
@Data
public class PlatformTemplateSaveDTO {

    @NotBlank(message = "模板名称不能为空")
    @Size(max = 64, message = "模板名称不能超过 64 字")
    private String tmplName;

    @NotBlank(message = "模板内容不能为空")
    private String contentJson;

    @Size(max = 1000, message = "变更说明不能超过 1000 字")
    private String changelog;
}
