package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 文档历史版本。对应 project_doc_version。
// 只在"发布"时写入一行，草稿不写；回滚与 diff 都以这里为基准。
@Data
@TableName("project_doc_version")
public class ProjectDocVersionEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long docId;

    private Integer versionNo;

    private String title;

    private String contentJson;

    private String contentMd;

    private Long editorId;

    private String changeNote;

    private LocalDateTime createTime;
}
