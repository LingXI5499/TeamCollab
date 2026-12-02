package com.teamcollab.vo;

import lombok.Data;

// 秒传预检结果。
// hit=true 表示同项目内已有同哈希文件，已直接建好记录，前端不必再传二进制。
@Data
public class FileCheckResultVO {

    private boolean hit;

    private FileVO file;

    private String message;
}
