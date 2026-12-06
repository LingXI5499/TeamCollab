package com.teamtask.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("project_member")
public class ProjectMember {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long projectId;
    private Long userId;
    private String projectRole;
    private LocalDateTime createdAt;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String userName;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String departmentName;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String positionName;
}
