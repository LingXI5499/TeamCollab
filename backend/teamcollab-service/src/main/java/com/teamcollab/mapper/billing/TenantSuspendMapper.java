package com.teamcollab.mapper.billing;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Param;

// 租户停服（催收最后一步）。
//
// 为什么放在 billing 而不是 tenant 模块：停服是催收链路的一个动作，
// 由 DunningScanJob 在"逾期 O7 仍未付款"时触发。
// 这里只做一条最小 UPDATE，不读租户业务数据。
// 线 2 交付 TenantService 后，应改为调用 TenantService.suspend(tenantId, reason)，
// 届时删掉本接口，避免长期直连他人模块的表。
public interface TenantSuspendMapper {

    @InterceptorIgnore(tenantLine = "true")
    int suspendTenant(@Param("tenantId") Long tenantId);

    // 当前状态，用于避免重复停服与跳过已注销租户
    @InterceptorIgnore(tenantLine = "true")
    String selectStatus(@Param("tenantId") Long tenantId);
}
