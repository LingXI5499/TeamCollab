package com.teamcollab.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

// 发布入参。发布才落历史版本，草稿保存不写 project_doc_version。
@Data
public class DocPublishDTO {

    @Size(max = 255, message = "变更说明不能超过 255 字符")
    private String changeNote;
}
