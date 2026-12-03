package com.teamcollab.service.support;

import com.teamcollab.dto.TicketAssignDTO;
import com.teamcollab.dto.TicketCloseDTO;
import com.teamcollab.dto.TicketCreateDTO;
import com.teamcollab.dto.TicketReplyDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.TicketReplyVO;
import com.teamcollab.vo.TicketVO;

// 工单服务。
// 工单只是"求助记录"，处理过程不写回业务表：
// 客服要看业务正文必须走 support_grant 只读授权（≤24h）。
// 状态机：OPEN → PROCESSING → WAITING/RESOLVED → CLOSED，客户回复可把 RESOLVED 拉回 PROCESSING。
public interface TicketService {

    // 提交工单：租户成员或客服代建
    TicketVO create(TicketCreateDTO dto);

    // 租户看自己的工单
    PageResult<TicketVO> myTickets(String status, String category, int page, int size);

    // 客服工单台：跨租户
    PageResult<TicketVO> platformTickets(Long tenantId, String status, String category,
                                         Long assigneeId, int page, int size);

    // 详情：租户视角自动过滤内部备注
    TicketVO detail(Long id);

    void assign(Long id, TicketAssignDTO dto);

    // 回复：客服首次回复会写 first_response_at（SLA 计时结束）
    TicketReplyVO reply(Long id, TicketReplyDTO dto);

    void resolve(Long id);

    // 关闭并记满意度；平台客服关闭走 requireAcrossTenant
    void close(Long id, TicketCloseDTO dto);

    // 租户 BOSS 关闭自己的工单：只允许当前租户内、且非他人提交的工单
    void closeByTenant(Long id, TicketCloseDTO dto);

    // 扫出超时未响应的工单并标记逾期，返回处理条数
    int escalateOverdue();
}
