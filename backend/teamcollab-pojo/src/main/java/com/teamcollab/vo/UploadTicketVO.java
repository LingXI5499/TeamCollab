package com.teamcollab.vo;

import lombok.Data;

// 直传凭证。
// 前端拿到 uploadUrl 直接 PUT 二进制，后端只落元数据。
@Data
public class UploadTicketVO {

    // 对象存储 key，落元数据时原样带回
    private String key;

    private String uploadUrl;

    private String method;

    private Long expiresInSeconds;
}
