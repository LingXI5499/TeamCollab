package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("project_file")
public class ProjectFile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long projectId;
    private Long folderId;
    private String name;
    private String path;
    private Long size;
    private String mimeType;
    private Long uploaderId;
    private LocalDateTime createdAt;

    @TableField(exist = false)
    private String uploaderName;
}
