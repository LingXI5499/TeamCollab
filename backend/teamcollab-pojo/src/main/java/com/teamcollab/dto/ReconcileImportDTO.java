package com.teamcollab.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// 渠道账单导入入参。
// 真实场景是从渠道下载 CSV 再解析，这里做成结构化入参，由适配器负责解析后调用，
// 对账服务本身只认"渠道 + 流水 + 金额"三件事。
@Data
public class ReconcileImportDTO {

    @NotBlank(message = "渠道不能为空")
    private String channel;

    @NotEmpty(message = "账单明细不能为空")
    @Valid
    private List<BillItem> bills;

    // 单条账单行
    @Data
    public static class BillItem {

        @NotBlank(message = "渠道流水号不能为空")
        private String tradeNo;

        // PAY 收款 / REFUND 退款
        @NotBlank(message = "账单类型不能为空")
        private String billType;

        @NotNull(message = "金额不能为空")
        private BigDecimal amount;

        private BigDecimal fee;

        @NotNull(message = "账单时间不能为空")
        private LocalDateTime billTime;

        // 原始行，便于事后核对
        private String rawBody;
    }
}
