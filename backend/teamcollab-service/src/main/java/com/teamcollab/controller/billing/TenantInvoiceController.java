package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.InvoiceService;
import com.teamcollab.vo.InvoiceVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 租户发票查询：客户在账单页能看到自己有哪些票、哪些已开、哪些被红冲。
@RestController
@RequestMapping("/api/billing/invoices")
public class TenantInvoiceController {

    private final InvoiceService invoiceService;

    public TenantInvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    @RequirePerm("team:billing:view")
    public PageResult<InvoiceVO> list(@RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        return invoiceService.myInvoices(status, page, size <= 0 ? 20 : Math.min(size, 100));
    }
}
