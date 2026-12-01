package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 文件历史版本。对应 project_file_version。
// 覆盖上传生成新版本，旧版本可下载与回滚；(file_id, version_no) 唯一。
@Data
@TableName("project_file_version")
public class ProjectFileVersionEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long fileId;

    private Integer versionNo;

    private String storageKey;

    private Long fileSize;

    private String fileHash;

    private Long uploaderId;

    private String changeNote;

    private LocalDateTime createTime;
}
