package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 文件出参。不外传 storage_key：文件只能用签名 URL 下载，不能直连对象存储。
@Data
public class FileVO {

    private Long id;

    private Long projectId;

    private Long folderId;

    private String fileName;

    private String fileExt;

    private String mimeType;

    private Long fileSize;

    private String fileHash;

    private Integer versionNo;

    private Long uploaderId;

    private String status;

    private LocalDateTime updateTime;
}
