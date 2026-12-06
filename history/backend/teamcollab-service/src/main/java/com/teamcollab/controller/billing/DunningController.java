package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.DunningPatchDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.DunningService;
import com.teamcollab.vo.DunningTaskVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 平台催收接口：看板、手工催一次、跳过/恢复。
// 催收任务的生成是自动的（支付成功时按服务期建整条链），这里只做人工干预。
@RestController
@RequestMapping("/api/platform/dunning-tasks")
public class DunningController {

    private final DunningService dunningService;

    public DunningController(DunningService dunningService) {
        this.dunningService = dunningService;
    }

    @GetMapping
    @RequirePerm("platform:order:view")
    public PageResult<DunningTaskVO> list(@RequestParam(required = false) Long tenantId,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) String stage,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return dunningService.list(tenantId, status, stage, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 立即催一次
    @PostMapping("/{id}/reminders")
    @RequirePerm("platform:order:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remind(@PathVariable Long id) {
        dunningService.remind(id);
    }

    // 跳过（本次先不催）或恢复；必须写原因
    @PatchMapping("/{id}")
    @RequirePerm("platform:order:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void patch(@PathVariable Long id, @Valid @RequestBody DunningPatchDTO dto) {
        dunningService.patch(id, dto);
    }
}
