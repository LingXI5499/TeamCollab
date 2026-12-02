package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.InvoiceIssueDTO;
import com.teamcollab.dto.InvoiceVoidDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.InvoiceService;
import com.teamcollab.vo.InvoiceVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 平台发票接口：开票、红冲、发票列表。
// 一张订单同时只能有一张有效票，重复开票返回 409。
@RestController
@RequestMapping("/api/platform/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    @RequirePerm("platform:finance:invoice:view")
    public PageResult<InvoiceVO> list(@RequestParam(required = false) Long tenantId,
                                      @RequestParam(required = false) String orderNo,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        return invoiceService.platformList(tenantId, orderNo, status, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 开票：金额取订单实付，前端传的金额不采信
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:finance:invoice:issue")
    public InvoiceVO issue(@Valid @RequestBody InvoiceIssueDTO dto) {
        return invoiceService.issue(dto);
    }

    // 红冲：原票置 VOID，另起一张负数票指向原票
    @PostMapping("/{id}/void")
    @RequirePerm("platform:finance:invoice:issue")
    public InvoiceVO voidInvoice(@PathVariable Long id, @Valid @RequestBody InvoiceVoidDTO dto) {
        return invoiceService.voidInvoice(id, dto.getReason());
    }
}
