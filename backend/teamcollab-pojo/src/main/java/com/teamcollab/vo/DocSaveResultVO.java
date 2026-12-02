package com.teamcollab.vo;

import lombok.Data;

import java.time.LocalDateTime;

// 保存草稿的返回：新版本号与保存时间，前端据此更新本地 version 基准。
@Data
public class DocSaveResultVO {

    private Integer version;

    private LocalDateTime savedAt;
}
