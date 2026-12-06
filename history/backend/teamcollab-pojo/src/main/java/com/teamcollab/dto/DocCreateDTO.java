package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 新建文档入参。
@Data
public class DocCreateDTO {

    // 父页面，0 为根
    private Long parentId;

    @NotBlank(message = "文档标题不能为空")
    @Size(max = 200, message = "标题不能超过 200 字符")
    private String title;

    // 初始内容，可为空（空文档）
    private Object contentJson;
}
