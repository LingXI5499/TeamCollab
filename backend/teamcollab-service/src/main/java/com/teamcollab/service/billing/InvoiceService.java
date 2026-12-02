package com.teamcollab.service.billing;

import com.teamcollab.dto.InvoiceIssueDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.InvoiceVO;

// 发票服务。
// 两条硬规则：
//   1) 一张订单同时只能有一张有效票（PENDING/ISSUED），第二张返回 409；作废票不占槽位
//   2) 已开票的订单退款时先红冲再退款，红冲票指向原票，金额取负
public interface InvoiceService {

    // 平台开票。传了发票号直接置 ISSUED，没传先落 PENDING 等实际开具
    InvoiceVO issue(InvoiceIssueDTO dto);

    // 作废/红冲：原票置 VOID，另起一张 RED 票指向它
    InvoiceVO voidInvoice(Long id, String reason);

    // 平台发票列表（跨租户）
    PageResult<InvoiceVO> platformList(Long tenantId, String orderNo, String status, int page, int size);

    // 租户自己的发票
    PageResult<InvoiceVO> myInvoices(String status, int page, int size);

    // 退款前红冲：有有效票就红冲并返回红冲票 ID，没有返回 null。
    // tenantId 由调用方给出：退款链路里没有登录租户上下文，必须显式指定
    Long redFlushForRefund(String orderNo, Long tenantId, Long operatorId, String reason);
}
