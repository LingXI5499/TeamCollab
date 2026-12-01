package com.teamcollab.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 数据包下载凭证：签名 URL + 过期时间，7 天后失效
@Data
public class DataPackageVO {

    private String downloadUrl;

    private LocalDateTime expireAt;
}
