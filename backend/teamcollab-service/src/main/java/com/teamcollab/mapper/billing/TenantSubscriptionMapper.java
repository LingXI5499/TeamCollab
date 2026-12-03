package com.teamcollab.mapper.billing;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.TenantSubscriptionEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

// 订阅权益快照数据访问。SQL 见 resources/mapper/billing/TenantSubscriptionMapper.xml。
// 本表有 tenant_id 且不在 ignore-tables，会自动追加租户条件；
// 无登录态场景（MQ 消费、定时任务）必须先 TenantContext.runAs(tenantId, ...) 再调用。
public interface TenantSubscriptionMapper {

    // 最新 ACTIVE 快照：权益判定的唯一入口
    TenantSubscriptionEntity selectLatestActive(@Param("tenantId") Long tenantId);

    // 覆盖今天的 ACTIVE 快照：续费单提前支付后，当前页仍应展示本期而不是未来一期
    TenantSubscriptionEntity selectCurrentActive(@Param("tenantId") Long tenantId);

    TenantSubscriptionEntity selectById(@Param("id") Long id);

    // 当前最大序号，新快照取 +1
    Integer selectMaxSeq(@Param("tenantId") Long tenantId);

    // 权益变更链，客服排障要看"什么时候改过什么"
    List<TenantSubscriptionEntity> selectHistory(@Param("tenantId") Long tenantId,
                                                 @Param("limit") int limit);

    int insert(TenantSubscriptionEntity subscription);

    // 旧快照置 SUPERSEDED：保留历史，不删除
    int supersede(@Param("id") Long id);

    // 退款回收权益：把当前 ACTIVE 快照置 REVOKED
    int revoke(@Param("id") Long id);

    // 快到期且仍 ACTIVE 的订阅，催收与续费提醒用。
    // 定时任务无租户上下文，跳过租户拦截器跨租户扫；调用方逐条 runAs 再处理。
    @InterceptorIgnore(tenantLine = "true")
    List<TenantSubscriptionEntity> selectExpiring(@Param("deadline") LocalDate deadline,
                                                  @Param("limit") int limit);
}
