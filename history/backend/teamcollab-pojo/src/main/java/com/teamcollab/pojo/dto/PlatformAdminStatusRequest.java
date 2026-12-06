package com.teamcollab.pojo.dto;

import lombok.Data;

// 平台账号启停：软停用，保留审计
@Data
public class PlatformAdminStatusRequest {

    private Integer status;
}
