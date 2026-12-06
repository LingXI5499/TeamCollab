package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 上传确认入参。
// 流程：先取直传凭证 → 前端 PUT 二进制 → 再调本接口落元数据。
// storageKey 由服务端在发凭证时生成并回传，这里带回来校验归属，不接受前端随便给 key。
@Data
public class FileUploadConfirmDTO {

    // 根目录（folderId=0）时必填：目录行不存在，无法从目录反查项目
    private Long projectId;

    @NotNull(message = "目录不能为空")
    private Long folderId;

    @NotBlank(message = "文件名不能为空")
    @Size(max = 255, message = "文件名不能超过 255 字符")
    private String fileName;

    @NotNull(message = "文件大小不能为空")
    private Long fileSize;

    // 内容 SHA-256，秒传与去重依据
    @Size(max = 64, message = "文件哈希不能超过 64 字符")
    private String fileHash;

    private String mimeType;

    // 发凭证时服务端给的 key；秒传场景为空
    @Size(max = 255, message = "存储 key 不能超过 255 字符")
    private String storageKey;

    // 覆盖上传时的变更说明
    @Size(max = 255, message = "变更说明不能超过 255 字符")
    private String changeNote;
}
