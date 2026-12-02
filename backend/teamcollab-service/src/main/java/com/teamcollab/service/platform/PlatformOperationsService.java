package com.teamcollab.service.platform;

import com.teamcollab.dto.PlatformTenantCreateDTO;
import com.teamcollab.pojo.vo.PlatformDashboardVO;
import com.teamcollab.pojo.vo.PlatformTenantApplyVO;
import com.teamcollab.pojo.vo.PlatformTenantVO;
import com.teamcollab.result.PageResult;

// 平台运营：看板、租户、开通申请
public interface PlatformOperationsService {

    PlatformDashboardVO dashboard();

    PageResult<PlatformTenantVO> tenants(String keyword, String status, String planCode, int page, int size);

    PlatformTenantVO tenantDetail(Long id);

    PlatformTenantVO createTenant(PlatformTenantCreateDTO request);

    PageResult<PlatformTenantApplyVO> applies(String status, int page, int size);

    PlatformTenantVO approveApply(Long id);

    void rejectApply(Long id, String reason);

    PlatformTenantApplyVO createApply(com.teamcollab.dto.PlatformApplyCreateDTO request);
}
