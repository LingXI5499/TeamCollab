package com.teamcollab.service.tenant;

import com.teamcollab.pojo.dto.OffboardingApplyRequest;
import com.teamcollab.pojo.dto.OffboardingReviewRequest;
import com.teamcollab.pojo.vo.DataPackageVO;
import com.teamcollab.pojo.vo.OffboardingVO;

import java.util.List;

// 租户注销与数据交付：OWNER 申请、平台审批、打包推进、数据包下载
public interface TenantOffboardingService {

    // OWNER 发起注销申请
    OffboardingVO apply(Long teamId, OffboardingApplyRequest request);

    // 查询该租户的注销进度
    List<OffboardingVO> list(Long teamId);

    // 平台审批与打包推进，状态机跳步返回 409
    OffboardingVO review(Long teamId, Long id, OffboardingReviewRequest request);

    // 数据包下载凭证，7 天有效
    DataPackageVO dataPackage(Long teamId, Long id);
}
