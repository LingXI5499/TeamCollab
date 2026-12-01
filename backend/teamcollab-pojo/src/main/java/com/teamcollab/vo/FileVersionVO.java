package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 文件历史版本出参。
@Data
public class FileVersionVO {

    private Integer versionNo;

    private Long fileSize;

    private String fileHash;

    private Long uploaderId;

    private String changeNote;

    private LocalDateTime createTime;
}
