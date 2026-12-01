package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 评论解决/重新打开入参。
@Data
public class DocCommentResolveDTO {

    @NotNull(message = "解决状态不能为空")
    private Boolean resolved;
}
