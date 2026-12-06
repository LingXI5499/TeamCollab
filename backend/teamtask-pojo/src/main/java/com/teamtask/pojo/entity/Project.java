package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.teamtask.common.enums.ProjectStatus;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("project")
public class Project {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String name;
    private String code;
    private String description;
    private String projectType;
    private ProjectStatus status;
    private Long ownerId;
    private LocalDate startDate;
    private LocalDate endDate;
    private Long chatChannelId;
    private Long rootFolderId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String ownerName;
    @TableField(exist = false)
    private Long taskTotal;
    @TableField(exist = false)
    private Long taskDone;
    @TableField(exist = false)
    private Long memberCount;
}
