package com.teamcollab.service.support;

import com.teamcollab.dto.GrantApproveDTO;
import com.teamcollab.dto.GrantRequestDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.GrantVO;

import java.util.List;

// 客服只读授权服务。
// 三条硬规则（都是为了让"客服能排障但看不到不该看的"成立）：
//   1) 只能申请 *:view 只读权限，带写权限直接 403
//   2) 窗口 ≤ 24 小时，服务端先拦一遍，数据库 chk_grant_24h 再兜一遍
//   3) 必须租户 OWNER/ADMIN 批准才生效，到期自动失效，撤销留痕
public interface GrantService {

    // 客服发起申请（需要工单或明确租户）
    GrantVO request(GrantRequestDTO dto);

    // 租户 OWNER/ADMIN 批准或驳回
    GrantVO approve(Long id, GrantApproveDTO dto);

    // 租户提前撤销
    void revoke(Long id);

    // 某工单下的授权记录（客服视角）
    List<GrantVO> byTicket(Long ticketId);

    // 本租户的授权台账
    PageResult<GrantVO> myTenantGrants(int page, int size);

    // 到期失效兜底（定时任务调用），返回处理条数
    int expireDue();
}
