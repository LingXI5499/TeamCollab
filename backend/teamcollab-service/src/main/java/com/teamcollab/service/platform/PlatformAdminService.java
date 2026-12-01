package com.teamcollab.service.platform;

import com.teamcollab.pojo.dto.PlatformAdminCreateRequest;
import com.teamcollab.pojo.dto.PlatformAdminRoleAssignRequest;
import com.teamcollab.pojo.dto.PlatformAdminStatusRequest;
import com.teamcollab.pojo.dto.PlatformAdminUpdateRequest;
import com.teamcollab.pojo.vo.PlatformAdminVO;

import java.util.List;

// 平台账号管理：CRUD、授角色与超管转让
public interface PlatformAdminService {

    List<PlatformAdminVO> listAdmins();

    PlatformAdminVO createAdmin(PlatformAdminCreateRequest request);

    void updateAdmin(Long id, PlatformAdminUpdateRequest request);

    void updateStatus(Long id, PlatformAdminStatusRequest request);

    void assignRoles(Long id, PlatformAdminRoleAssignRequest request);

    void transferSuperAdmin(Long id);
}
