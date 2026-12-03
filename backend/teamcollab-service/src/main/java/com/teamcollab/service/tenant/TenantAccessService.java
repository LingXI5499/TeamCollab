package com.teamcollab.service.tenant;

import com.teamcollab.vo.TenantAccessVO;

// 租户访问门槛：是否已充值、是否停用、是否过期
public interface TenantAccessService {

    TenantAccessVO evaluate(Long tenantId);

    void requireActive(Long tenantId);
}
