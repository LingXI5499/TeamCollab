package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 新建目录入参。
@Data
public class FolderCreateDTO {

    // 父目录，0 为根
    private Long parentId;

    @NotBlank(message = "目录名不能为空")
    @Size(max = 128, message = "目录名不能超过 128 字符")
    private String folderName;
}
