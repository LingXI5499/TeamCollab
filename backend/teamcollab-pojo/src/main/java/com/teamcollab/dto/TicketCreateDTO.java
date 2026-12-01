package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 提交工单入参。
// 租户成员提交时 submitter_type 由服务端按登录身份填，不接受前端指定。
@Data
public class TicketCreateDTO {

    @NotBlank(message = "工单分类不能为空")
    private String category;

    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题不能超过 128 字符")
    private String title;

    @NotBlank(message = "问题描述不能为空")
    private String content;

    // LOW / NORMAL / HIGH / URGENT
    private String priority;

    // 关联订单号，账单类工单常用
    @Size(max = 64, message = "订单号不能超过 64 字符")
    private String relatedOrderNo;

    // 是否需要客服申请业务只读授权
    private Integer needGrant;
}
