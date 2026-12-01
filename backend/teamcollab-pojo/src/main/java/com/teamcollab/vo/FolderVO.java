package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 目录出参。
@Data
public class FolderVO {

    private Long id;

    private Long parentId;

    private String folderName;

    private Integer sortNo;

    private LocalDateTime updateTime;

    // 目录下的文件数，前端树上显示角标
    private Integer fileCount;
}
