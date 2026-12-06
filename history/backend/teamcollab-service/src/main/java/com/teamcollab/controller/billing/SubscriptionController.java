package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.context.TenantContext;
import com.teamcollab.service.billing.PlanService;
import com.teamcollab.service.billing.SubscriptionService;
import com.teamcollab.service.tenant.TenantAccessService;
import com.teamcollab.vo.PlanVO;
import com.teamcollab.vo.SubscriptionVO;
import com.teamcollab.vo.TenantAccessVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 当前权益接口。
// 前端"我的套餐"、席位上限提示、项目数上限提示都读这里——
// 只看 tenant_subscription 最新 ACTIVE 快照，不看订单状态。
@RestController
@RequestMapping("/api/billing")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final PlanService planService;
    private final TenantAccessService tenantAccessService;

    public SubscriptionController(SubscriptionService subscriptionService, PlanService planService,
                                  TenantAccessService tenantAccessService) {
        this.subscriptionService = subscriptionService;
        this.planService = planService;
        this.tenantAccessService = tenantAccessService;
    }

    // 前端启动时先读这里：canUse=false 直接引导到订单页，不进入业务页
    @GetMapping("/access")
    public TenantAccessVO access() {
        return tenantAccessService.evaluate(TenantContext.get());
    }

    @GetMapping("/subscription")
    @RequirePerm("team:billing:view")
    public SubscriptionVO current() {
        return subscriptionService.current(TenantContext.get());
    }

    // 权益变更历史：客服排障时用，"什么时候变成这个套餐的"
    @GetMapping("/subscription/history")
    @RequirePerm("team:billing:view")
    public List<SubscriptionVO> history(@org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int limit) {
        return subscriptionService.history(TenantContext.get(), Math.min(Math.max(limit, 1), 100));
    }

    // 在售套餐：租户买套餐时看到的价目表。
    // 平台侧维护走 /api/platform/plans（platform:plan:manage），这里只给只读的在售版本。
    @GetMapping("/plans")
    @RequirePerm("team:billing:view")
    public List<PlanVO> plans() {
        return planService.listLatest();
    }
}
