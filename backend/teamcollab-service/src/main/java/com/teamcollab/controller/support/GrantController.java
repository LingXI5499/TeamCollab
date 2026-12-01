package com.teamcollab.controller.support;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.GrantApproveDTO;
import com.teamcollab.dto.GrantRequestDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.support.GrantService;
import com.teamcollab.vo.GrantVO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 客服只读授权接口：客服申请、租户批准/撤销、双方各自查看。
// 契约（docs/api-design.md §6）：
//   POST   /api/support/grants             客服申请（≤24h）
//   POST   /api/support/grants/{id}/approve 租户批准
//   DELETE /api/support/grants/{id}        租户撤销
@RestController
@RequestMapping("/api/support/grants")
public class GrantController {

    private final GrantService grantService;

    public GrantController(GrantService grantService) {
        this.grantService = grantService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("platform:support:grant:request")
    public GrantVO request(@Valid @RequestBody GrantRequestDTO dto) {
        return grantService.request(dto);
    }

    // 租户批准：只有 OWNER/ADMIN 有 team:settings:edit
    @PostMapping("/{id}/approve")
    @RequirePerm("team:settings:edit")
    public GrantVO approve(@PathVariable Long id, @Valid @RequestBody GrantApproveDTO dto) {
        return grantService.approve(id, dto);
    }

    @DeleteMapping("/{id}")
    @RequirePerm("team:settings:edit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable Long id) {
        grantService.revoke(id);
    }

    // 租户的授权台账
    @GetMapping
    @RequirePerm("team:settings:edit")
    public PageResult<GrantVO> list(@RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        return grantService.myTenantGrants(page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 客服查某个工单下的授权状态
    @GetMapping("/by-ticket/{ticketId}")
    @RequirePerm("platform:support:grant:view")
    public List<GrantVO> byTicket(@PathVariable Long ticketId) {
        return grantService.byTicket(ticketId);
    }
}
