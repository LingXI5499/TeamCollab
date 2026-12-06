package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.OrderCreateDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.OrderService;
import com.teamcollab.service.billing.PaymentService;
import com.teamcollab.vo.OrderVO;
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

// 租户账单接口：下单、我的订单、订单详情。
// 路径用 /api/billing/* 与退款接口 /api/billing/refunds 保持一致；
// 平台侧运营列表在 PlatformOrderController。
@RestController
@RequestMapping("/api/billing/orders")
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    public OrderController(OrderService orderService, PaymentService paymentService) {
        this.orderService = orderService;
        this.paymentService = paymentService;
    }

    // 下单。金额由服务端按套餐快照重算，请求体里没有金额字段可用
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("team:billing:pay")
    public OrderVO create(@Valid @RequestBody OrderCreateDTO dto) {
        return orderService.create(dto);
    }

    // 我的订单（本租户）
    @GetMapping
    @RequirePerm("team:billing:view")
    public PageResult<OrderVO> list(@RequestParam(required = false) String status,
                                    @RequestParam(required = false) String orderType,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        return orderService.myOrders(status, orderType, page, clampSize(size));
    }

    @GetMapping("/{orderNo}")
    @RequirePerm("team:billing:view")
    public OrderVO detail(@PathVariable String orderNo) {
        return orderService.detail(orderNo);
    }

    // MVP 演示支付：没有接真实渠道，BOSS 支付后立即生效
    @PostMapping("/{orderNo}/pay")
    @RequirePerm("team:billing:pay")
    public OrderVO pay(@PathVariable String orderNo) {
        paymentService.mockPay(orderNo);
        return orderService.detail(orderNo);
    }

    // 分页上限与全局 page.max-size 对齐，防止前端一次拉全表
    private int clampSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }
}
