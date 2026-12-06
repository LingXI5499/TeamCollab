package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 验证码：注册、绑定、找回密码共用，只存哈希
@Data
@TableName("verification_code")
public class VerificationCodeEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private String scene;

    private String channel;

    private String target;

    private String codeHash;

    private LocalDateTime expireAt;

    private LocalDateTime usedAt;

    private String sendIp;

    private Integer failCount;

    private LocalDateTime createTime;
}
