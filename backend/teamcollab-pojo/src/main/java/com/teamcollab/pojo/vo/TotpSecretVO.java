package com.teamcollab.pojo.vo;

import lombok.Data;

// TOTP 密钥生成结果：前端用 otpauthUrl 生成二维码
@Data
public class TotpSecretVO {

    private String secret;

    private String otpauthUrl;

    private long expiresIn;
}
