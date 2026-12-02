package com.teamcollab.mapper.platform;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.TenantEntity;
import com.teamcollab.pojo.vo.PlatformDashboardVO;
import com.teamcollab.pojo.vo.PlatformTenantApplyVO;
import com.teamcollab.pojo.vo.PlatformTenantVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

// 平台运营：看板聚合、跨租户列表、开通申请
@Mapper
public interface PlatformOperationsMapper {

    @InterceptorIgnore(tenantLine = "true")
    PlatformDashboardVO selectDashboard();

    @InterceptorIgnore(tenantLine = "true")
    List<PlatformDashboardVO.PlanSlice> selectPlanDistribution();

    @InterceptorIgnore(tenantLine = "true")
    List<PlatformDashboardVO.LifecycleSlice> selectLifecycleDistribution();

    @InterceptorIgnore(tenantLine = "true")
    List<PlatformTenantVO> selectRecentTenants(@Param("limit") int limit);

    @InterceptorIgnore(tenantLine = "true")
    PlatformTenantVO selectTenantById(@Param("id") Long id);

    @InterceptorIgnore(tenantLine = "true")
    List<PlatformTenantVO> selectTenants(@Param("keyword") String keyword,
                                         @Param("status") String status,
                                         @Param("planCode") String planCode,
                                         @Param("offset") int offset,
                                         @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countTenants(@Param("keyword") String keyword,
                      @Param("status") String status,
                      @Param("planCode") String planCode);

    @InterceptorIgnore(tenantLine = "true")
    List<PlatformTenantApplyVO> selectApplies(@Param("status") String status,
                                              @Param("offset") int offset,
                                              @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countApplies(@Param("status") String status);

    @InterceptorIgnore(tenantLine = "true")
    PlatformTenantApplyVO selectApplyById(@Param("id") Long id);

    @InterceptorIgnore(tenantLine = "true")
    int insertApply(@Param("id") Long id,
                    @Param("applyNo") String applyNo,
                    @Param("teamName") String teamName,
                    @Param("industry") String industry,
                    @Param("ownerName") String ownerName,
                    @Param("ownerEmail") String ownerEmail,
                    @Param("planCode") String planCode,
                    @Param("seatCount") Integer seatCount,
                    @Param("source") String source,
                    @Param("status") String status,
                    @Param("applicantId") Long applicantId);

    @InterceptorIgnore(tenantLine = "true")
    int updateApplyStatus(@Param("id") Long id,
                          @Param("status") String status,
                          @Param("tenantId") Long tenantId,
                          @Param("reviewerId") Long reviewerId,
                          @Param("rejectReason") String rejectReason);

    @InterceptorIgnore(tenantLine = "true")
    int countTenantCodePrefix(@Param("prefix") String prefix);

    @InterceptorIgnore(tenantLine = "true")
    BigDecimal selectPlanMonthlyPrice(@Param("planCode") String planCode);

    @InterceptorIgnore(tenantLine = "true")
    Integer selectPlanSeatLimit(@Param("planCode") String planCode);

    @InterceptorIgnore(tenantLine = "true")
    int insertTenant(TenantEntity entity);
}
