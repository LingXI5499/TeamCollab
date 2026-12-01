package com.teamcollab.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 平台审批与打包推进：一次只做一个动作，状态机跳步由服务端拒绝
@Data
public class OffboardingReviewRequest {

    // APPROVE 同意 / REJECT 驳回 / PACK 开始打包 / READY 打包完成 / COMPLETE 完成注销
    @NotBlank(message = "操作类型不能为空")
    @Pattern(regexp = "APPROVE|REJECT|PACK|READY|COMPLETE",
            message = "操作类型仅支持 APPROVE/REJECT/PACK/READY/COMPLETE")
    private String action;

    @Size(max = 255, message = "驳回原因不能超过 255 个字符")
    private String rejectReason;

    // READY 时必填：数据包对象存储 key
    private String dataPackageKey;

    // READY 时可选：数据包字节数
    private Long packageSize;
}
