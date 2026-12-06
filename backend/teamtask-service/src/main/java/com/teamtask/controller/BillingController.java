package com.teamtask.controller;

import com.teamtask.common.result.Result;
import com.teamtask.pojo.dto.OrderCreateRequest;
import com.teamtask.pojo.dto.RefundCreateRequest;
import com.teamtask.pojo.entity.RefundRecord;
import com.teamtask.pojo.entity.TenantOrder;
import com.teamtask.pojo.entity.TenantPackage;
import com.teamtask.pojo.entity.TenantSubscription;
import com.teamtask.service.BillingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;

    @GetMapping("/packages")
    public Result<List<TenantPackage>> packages() {
        return Result.ok(billingService.packages());
    }

    @GetMapping("/subscription")
    public Result<TenantSubscription> subscription() {
        return Result.ok(billingService.subscription());
    }

    @GetMapping("/orders")
    public Result<List<TenantOrder>> orders() {
        return Result.ok(billingService.orders());
    }

    @PostMapping("/orders")
    public Result<TenantOrder> createOrder(@Valid @RequestBody OrderCreateRequest request) {
        return Result.ok(billingService.createOrder(request));
    }

    @PostMapping("/orders/{id}/pay")
    public Result<TenantOrder> pay(@PathVariable Long id) {
        return Result.ok(billingService.pay(id));
    }

    @GetMapping("/refunds")
    public Result<List<RefundRecord>> refunds() {
        return Result.ok(billingService.refunds());
    }

    @PostMapping("/refunds")
    public Result<RefundRecord> refund(@Valid @RequestBody RefundCreateRequest request) {
        return Result.ok(billingService.createRefund(request));
    }
}
