package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 创建导出任务入参。
// 只描述"导什么、怎么导"，不传行数上限——上限由服务端固定 10 万行兜住。
@Data
public class ExportCreateDTO {

    // PROJECT_REPORT / TASK_LIST / MEMBER_LOAD / AUDIT_LOG / WIKI_PACKAGE / TENANT_DATA / ORDER_LIST
    @NotBlank(message = "导出类型不能为空")
    private String exportType;

    // 业务对象 ID，例如 projectId、docId
    private Long bizId;

    // 筛选条件，JSON 字符串原样存，由各类型的导出实现自己解析
    @Size(max = 2000, message = "筛选条件过长")
    private String paramsJson;

    // CSV / XLSX / ZIP / MD；当前实现支持 CSV 与 ZIP(文本打包)
    private String format;
}
