package com.teamcollab.pojo.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

// 验证码发送结果；debugCode 仅在本地演示配置打开时返回
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VerificationCodeVO {

    private long expiresIn;

    private long resendAfter;

    private String debugCode;
}
