package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 通知偏好。对应 notification_preference。
// (member_id, scene, channel) 唯一，退订就是在这里写 enabled=0。
// 站内信不可退订：IN_APP 的行即使存在也按"必收"处理。
@Data
@TableName("notification_preference")
public class NotificationPreferenceEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private Long memberId;

    private String scene;

    private String channel;

    // 1 接收 0 退订
    private Integer enabled;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
