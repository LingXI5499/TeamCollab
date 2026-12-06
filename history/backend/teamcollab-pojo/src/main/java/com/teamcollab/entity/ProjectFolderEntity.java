package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 项目文件目录。对应 project_folder。
// 树形结构，parent_id=0 为根；同项目同父目录下不重名（uk_folder_name）。
@Data
@TableName("project_folder")
public class ProjectFolderEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long projectId;

    private Long parentId;

    private String folderName;

    private Integer sortNo;

    private Long createdBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer isDeleted;
}
