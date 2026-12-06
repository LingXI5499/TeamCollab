package com.teamcollab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

// 新建话题群入参。channel_code 项目内唯一。
@Data
public class ChannelCreateDTO {

    @NotBlank(message = "频道编码不能为空")
    @Pattern(regexp = "^[a-z0-9_-]{2,64}$", message = "频道编码只允许小写字母、数字、下划线和中划线")
    private String channelCode;

    @NotBlank(message = "频道名称不能为空")
    @Size(max = 64, message = "频道名称不能超过 64 字符")
    private String channelName;
}
