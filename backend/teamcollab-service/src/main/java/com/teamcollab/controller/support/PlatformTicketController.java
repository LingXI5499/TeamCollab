package com.teamcollab.controller.support;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TicketAssignDTO;
import com.teamcollab.dto.TicketCloseDTO;
import com.teamcollab.dto.TicketReplyDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.platform.PlatformAdminService;
import com.teamcollab.service.support.TicketService;
import com.teamcollab.vo.TicketReplyVO;
import com.teamcollab.vo.TicketVO;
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

import java.util.List;
import java.util.Map;

// 客服工单台接口：跨租户列表、分派、回复（含内部备注）、标记解决、关闭。
// 走独立路径 /api/support/tickets/all 而不是复用租户接口：
// 两条查询的数据范围完全不同，混在一个方法里早晚会有人把租户条件漏掉。
@RestController
@RequestMapping("/api/support/tickets")
public class PlatformTicketController {

    private final TicketService ticketService;
    private final PlatformAdminService platformAdminService;

    public PlatformTicketController(TicketService ticketService, PlatformAdminService platformAdminService) {
        this.ticketService = ticketService;
        this.platformAdminService = platformAdminService;
    }

    // 分派下拉：只返回能处理工单的平台账号，不暴露账号管理页的其他字段
    @GetMapping("/staff-options")
    @RequirePerm("platform:ticket:view")
    public List<Map<String, String>> staffOptions() {
        return platformAdminService.listAdmins().stream()
                .filter(admin -> admin.getRoleCodes() != null
                        && admin.getRoleCodes().stream().anyMatch(code ->
                        "PLATFORM_SUPER_ADMIN".equals(code) || "PLATFORM_SUPPORT".equals(code)))
                .map(admin -> Map.of(
                        "id", String.valueOf(admin.getId()),
                        "username", admin.getUsername(),
                        "realName", admin.getRealName() == null ? "" : admin.getRealName()))
                .toList();
    }

    @GetMapping("/all")
    @RequirePerm("platform:ticket:view")
    public PageResult<TicketVO> list(@RequestParam(required = false) Long tenantId,
                                     @RequestParam(required = false) String status,
                                     @RequestParam(required = false) String category,
                                     @RequestParam(required = false) Long assigneeId,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return ticketService.platformTickets(tenantId, status, category, assigneeId,
                page, size <= 0 ? 20 : Math.min(size, 100));
    }

    @PostMapping("/{id}/assign")
    @RequirePerm("platform:ticket:assign")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@PathVariable Long id, @Valid @RequestBody TicketAssignDTO dto) {
        ticketService.assign(id, dto);
    }

    // isInternal=true 写内部备注，租户侧永远看不到
    @PostMapping("/{id}/staff-replies")
    @RequirePerm("platform:ticket:close")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketReplyVO reply(@PathVariable Long id, @Valid @RequestBody TicketReplyDTO dto) {
        return ticketService.reply(id, dto);
    }

    @PostMapping("/{id}/resolve")
    @RequirePerm("platform:ticket:close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@PathVariable Long id) {
        ticketService.resolve(id);
    }

    @PostMapping("/{id}/close")
    @RequirePerm("platform:ticket:close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@PathVariable Long id, @Valid @RequestBody TicketCloseDTO dto) {
        ticketService.close(id, dto);
    }
}
