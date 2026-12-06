package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 登录尝试日志，只追加，对应 login_log
@Data
@TableName("login_log")
public class LoginLogEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long userId;

    private Long adminId;

    private Long tenantId;

    private String loginType;

    private String result;

    private String ip;

    private String userAgent;

    private String failReason;

    private LocalDateTime createTime;
}
