package com.teamtask.controller;

import com.teamtask.common.result.PageResult;
import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.RefundAuditRequest;
import com.teamtask.pojo.entity.RefundRecord;
import com.teamtask.pojo.entity.TenantOrder;
import com.teamtask.service.PlatformOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
public class PlatformOrderController {

    private final PlatformOrderService orderService;

    @GetMapping("/orders")
    public Result<PageResult<TenantOrder>> orders(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size) {
        return Result.ok(orderService.pageOrders(keyword, status, page, size));
    }

    @GetMapping("/refunds")
    public Result<List<RefundRecord>> refunds(@RequestParam(required = false) String status) {
        return Result.ok(orderService.listRefunds(status));
    }

    @PostMapping("/refunds/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @Valid @RequestBody RefundAuditRequest request) {
        orderService.auditRefund(id, request);
        return Result.ok();
    }
}
