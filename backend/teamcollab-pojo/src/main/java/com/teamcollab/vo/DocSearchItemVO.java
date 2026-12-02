package com.teamcollab.vo;

import lombok.Data;

// 文档检索结果。highlight 是把命中词包上 <b> 的摘要片段。
@Data
public class DocSearchItemVO {

    private Long id;

    private Long projectId;

    private String title;

    private String highlight;

    private Integer versionNo;
}
