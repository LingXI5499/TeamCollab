package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目文件（指向当前版本）。对应 project_file。
// 文件本体只在对象存储，库里只存 storage_key；版本历史在 project_file_version。
@Data
@TableName("project_file")
public class ProjectFileEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long projectId;

    // 0 为根目录
    private Long folderId;

    private String fileName;

    // 扩展名，小写
    private String fileExt;

    private String mimeType;

    private Long fileSize;

    // 内容 SHA-256，秒传与去重依据
    private String fileHash;

    private String storageKey;

    private Integer versionNo;

    private Long uploaderId;

    // ACTIVE / ARCHIVED
    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer isDeleted;
}
