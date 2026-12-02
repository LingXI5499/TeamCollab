package com.teamcollab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

// 保存草稿入参。
// version 是乐观锁：前端必须回传自己基于哪个版本编辑，防止整篇覆盖别人的修改。
// 协同编辑（Yjs）走 WS 二进制帧，不走这个接口。
@Data
public class DocSaveDTO {

    // 块结构，前端直接传对象，服务端序列化成 content_json
    private Object contentJson;

    @NotNull(message = "版本号不能为空")
    private Integer version;
}
