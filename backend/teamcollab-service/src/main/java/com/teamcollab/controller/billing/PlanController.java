package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.PlanCreateDTO;
import com.teamcollab.dto.PlanPriceDTO;
import com.teamcollab.dto.PlanUpdateDTO;
import com.teamcollab.service.billing.PlanService;
import com.teamcollab.vo.PlanVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 平台套餐接口。路径与权限码对齐 docs/api-design.md §8。
// 只有超管有 platform:plan:manage（客服的权限集合里已排除），所以改价天然只有超管能调。
// 显式指定 Bean 名，避免与周/日计划的 PlanController 同名冲突。
@RestController("billingPlanController")
@RequestMapping("/api/platform/plans")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    // 套餐列表：每个编码只返回最新版本，历史版本不干扰运营视线
    @GetMapping
    @RequirePerm("platform:plan:view")
    public List<PlanVO> list() {
        return planService.listLatest();
    }

    @GetMapping("/{id}")
    @RequirePerm("platform:plan:view")
    public PlanVO detail(@PathVariable Long id) {
        return planService.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:plan:manage")
    public PlanVO create(@Valid @RequestBody PlanCreateDTO dto) {
        return planService.create(dto);
    }

    // 只改权益，不动价格
    @PutMapping("/{id}")
    @RequirePerm("platform:plan:manage")
    public PlanVO update(@PathVariable Long id, @Valid @RequestBody PlanUpdateDTO dto) {
        return planService.update(id, dto);
    }

    // 改价：生成新版本，旧版本下架，历史订单仍按自己的版本履约
    @PutMapping("/{id}/price")
    @RequirePerm("platform:plan:manage")
    public PlanVO changePrice(@PathVariable Long id, @Valid @RequestBody PlanPriceDTO dto) {
        return planService.changePrice(id, dto);
    }
}
