package com.teamcollab.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

// 催收任务。对应 dunning_task。
// 阶段：T7/T3/T1 到期前提醒，O1/O7 逾期提醒，SUSPEND 停服。
// (order_no, stage) 唯一：同一订单同一阶段只催一次，重复扫描不会重复打扰客户。
// 这里刻意不用延迟队列而是定时扫表——运营要能"这次先别催"，延迟队列做不到。
@Data
@TableName("dunning_task")
public class DunningTaskEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private Long tenantId;

    private String orderNo;

    // T7 / T3 / T1 / O1 / O7 / SUSPEND
    private String stage;

    // EMAIL / SMS / IN_APP / BOTH
    private String channel;

    private Integer remindCount;

    // 下次执行时间，PENDING 状态必须有值
    private LocalDateTime nextRunAt;

    private LocalDateTime lastRemindAt;

    // PENDING / RUNNING / SENT / SKIPPED / DONE
    private String status;

    private String note;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
