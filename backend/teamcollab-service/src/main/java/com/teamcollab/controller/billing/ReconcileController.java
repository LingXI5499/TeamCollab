package com.teamcollab.controller.billing;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.ReconDiffResolveDTO;
import com.teamcollab.dto.ReconcileImportDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.billing.ReconcileService;
import com.teamcollab.vo.ReconDiffVO;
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

import java.util.Map;

// 平台对账接口：导入渠道账单、看差异池、处理差异。
// 契约里只有 POST /api/platform/reconcile；差异池的列表与处理是本线补充的
// 两个只读/处理接口，已同步到 docs/api-design.md §8 的补充说明。
@RestController
@RequestMapping("/api/platform/reconcile")
public class ReconcileController {

    private final ReconcileService reconcileService;

    public ReconcileController(ReconcileService reconcileService) {
        this.reconcileService = reconcileService;
    }

    // 导入并比对，返回本次新入池的差异条数
    @PostMapping
    @RequirePerm("platform:order:manage")
    public Map<String, Object> importBills(@Valid @RequestBody ReconcileImportDTO dto) {
        int diffCount = reconcileService.importAndCompare(dto);
        return Map.of("imported", dto.getBills().size(), "newDiffs", diffCount);
    }

    @GetMapping("/diffs")
    @RequirePerm("platform:order:view")
    public PageResult<ReconDiffVO> listDiffs(@RequestParam(required = false) String status,
                                             @RequestParam(required = false) String channel,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return reconcileService.listDiffs(status, channel, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 处理差异：必须带说明，处理人从登录态取
    @PatchMapping("/diffs/{id}")
    @RequirePerm("platform:order:manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@PathVariable Long id, @Valid @RequestBody ReconDiffResolveDTO dto) {
        reconcileService.resolveDiff(id, dto);
    }

    // 未处理差异数，运营看板红点
    @GetMapping("/open-count")
    @RequirePerm("platform:order:view")
    public Map<String, Object> openCount() {
        return Map.of("open", reconcileService.countOpen());
    }
}
