package com.teamcollab.vo;

import lombok.Data;

// 预览结果。
// Office 需要异步转 PDF，未就绪时 converting=true，前端显示"转换中"。
@Data
public class FilePreviewVO {

    // 可预览时的签名地址
    private String url;

    private boolean previewable;

    // 正在转换（Office 文档）
    private boolean converting;

    private String message;
}
