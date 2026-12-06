package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 秒传预检入参。
// 命中时后端直接建记录（0 字节传输），所以必须带上落库需要的信息。
@Data
public class FileCheckHashDTO {

    // 根目录（folderId=0）时必填
    private Long projectId;

    @NotNull(message = "目录不能为空")
    private Long folderId;

    @NotBlank(message = "文件名不能为空")
    @Size(max = 255, message = "文件名不能超过 255 字符")
    private String fileName;

    @NotBlank(message = "文件哈希不能为空")
    @Size(max = 64, message = "文件哈希不能超过 64 字符")
    private String fileHash;

    private Long fileSize;

    private String mimeType;
}
