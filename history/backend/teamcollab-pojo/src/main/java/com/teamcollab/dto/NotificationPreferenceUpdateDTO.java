package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

// 通知偏好批量更新入参。
// 前端一次提交"场景 × 渠道"的所有开关，避免逐条请求。
@Data
public class NotificationPreferenceUpdateDTO {

    @NotNull(message = "偏好项不能为空")
    private List<Item> items;

    @Data
    public static class Item {

        @NotBlank(message = "场景不能为空")
        private String scene;

        @NotBlank(message = "渠道不能为空")
        private String channel;

        @NotNull(message = "开关不能为空")
        private Integer enabled;
    }
}
