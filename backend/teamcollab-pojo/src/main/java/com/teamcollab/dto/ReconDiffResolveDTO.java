package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 对账差异处理入参。
// 处理必须填说明，且要留处理人：差异是钱的问题，不能悄悄关掉。
@Data
public class ReconDiffResolveDTO {

    // RESOLVED 已核实 / IGNORED 判定无需处理
    @NotBlank(message = "处理结论不能为空")
    private String status;

    @NotBlank(message = "处理说明不能为空")
    @Size(max = 512, message = "处理说明不能超过 512 字符")
    private String remark;
}
