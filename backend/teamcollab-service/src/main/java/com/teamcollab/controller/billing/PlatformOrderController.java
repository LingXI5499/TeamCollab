package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.PlatformOrderCreateDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.OrderService;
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

// 平台订单接口：跨租户运营视图与关单。
// 平台接口不传 X-Tenant-Id，查询走 @InterceptorIgnore 的跨租户 SQL。
@RestController
@RequestMapping("/api/platform/orders")
public class PlatformOrderController {

    private final OrderService orderService;

    public PlatformOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @RequirePerm("platform:order:view")
    public PageResult<OrderVO> list(@RequestParam(required = false) Long tenantId,
                                    @RequestParam(required = false) String status,
                                    @RequestParam(required = false) String orderType,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        return orderService.platformOrders(tenantId, status, orderType, page, safeSize);
    }

    // 代租户创建待支付订单：平台只传租户，金额与套餐由服务端固定
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:order:manage")
    public OrderVO create(@Valid @RequestBody PlatformOrderCreateDTO dto) {
        return orderService.createForTenant(dto.getTenantId(), dto.getIdempotencyKey());
    }

    // 关单：只对待支付订单生效，会释放锁定的优惠券
    @PostMapping("/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequirePerm("platform:order:manage")
    public void close(@PathVariable Long id) {
        orderService.close(id);
    }
}
