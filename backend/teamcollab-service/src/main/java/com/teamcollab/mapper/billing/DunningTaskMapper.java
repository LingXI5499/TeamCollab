package com.teamcollab.mapper.billing;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.DunningTaskEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 催收任务数据访问。SQL 见 resources/mapper/billing/DunningTaskMapper.xml。
// uk_order_stage(order_no, stage) 保证同一订单同一阶段只催一次。
public interface DunningTaskMapper {

    int insert(DunningTaskEntity task);

    // 平台催收看板：跨租户
    @InterceptorIgnore(tenantLine = "true")
    List<DunningTaskEntity> selectPlatformPage(@Param("tenantId") Long tenantId,
                                               @Param("status") String status,
                                               @Param("stage") String stage,
                                               @Param("offset") int offset,
                                               @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countPlatformPage(@Param("tenantId") Long tenantId,
                           @Param("status") String status,
                           @Param("stage") String stage);

    @InterceptorIgnore(tenantLine = "true")
    DunningTaskEntity selectById(@Param("id") Long id);

    DunningTaskEntity selectByOrderStage(@Param("orderNo") String orderNo,
                                         @Param("stage") String stage);

    // 到期任务：定时任务跨租户扫
    @InterceptorIgnore(tenantLine = "true")
    List<DunningTaskEntity> selectDue(@Param("now") LocalDateTime now,
                                      @Param("limit") int limit);

    // 抢占：PENDING → RUNNING，多实例同时扫到同一批时只有一个能抢到
    int claim(@Param("id") Long id);

    int markSent(@Param("id") Long id, @Param("remindCount") int remindCount);

    int markSkipped(@Param("id") Long id, @Param("note") String note);

    // 客户完成支付：未执行的任务全部置 DONE
    int markDoneByOrder(@Param("orderNo") String orderNo);

    // 平台手工恢复：SKIPPED → PENDING，重新排期
    int restore(@Param("id") Long id, @Param("nextRunAt") LocalDateTime nextRunAt);
}
