package com.teamcollab.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

// 通知派发指令。这是 outbox 事件 payload 的结构，也是 NotifyListener 的入参。
// 设计成"指令"而不是"文案"：文案只从 notification_template 取，
// 业务侧只说"发哪个模板、给谁、变量是什么"，代码里不拼字符串。
@Data
public class NotificationDispatchDTO {

    // 租户。必须放在 payload 里：MQ 消费只拿得到 payload，拿不到信封头，
    // 没有它就没法给租户表做隔离（消费线程也没有登录上下文）
    private Long tenantId;

    // 模板编码，如 ORDER_PAID / REFUND_APPROVED / DUNNING_T3
    private String templateCode;

    // 业务场景，与模板 scene 对应，用于查通知偏好
    private String scene;

    // 接收人策略：TENANT_ADMIN（租户组长+管理员）或 EXPLICIT（用 receiverIds）
    private String receivers;

    // 显式接收人（tenant_member.id），receivers=EXPLICIT 时使用
    private List<Long> receiverIds;

    // 业务类型与业务主键，前端点通知时跳转用
    private String bizType;

    private Long bizId;

    // 业务单号，便于客服按单号搜通知
    private String bizNo;

    private String linkUrl;

    // 模板变量，键与模板里的 ${var} 对应
    private Map<String, Object> variables;
}
