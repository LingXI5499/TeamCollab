package com.teamcollab.controller.support;

import com.teamcollab.aspect.RequirePerm;
import com.teamcollab.dto.TicketAssignDTO;
import com.teamcollab.dto.TicketCloseDTO;
import com.teamcollab.dto.TicketCreateDTO;
import com.teamcollab.dto.TicketReplyDTO;
import com.teamcollab.result.PageResult;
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

// 工单接口：租户提交与查看 + 客服处理，同一组路径按权限码区分视角。
// 权限码：team:support:ticket:create / view（租户），platform:ticket:*（客服）。
@RestController
@RequestMapping("/api/support/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePerm("team:support:ticket:create")
    public TicketVO create(@Valid @RequestBody TicketCreateDTO dto) {
        return ticketService.create(dto);
    }

    // 租户看自己的；客服的跨租户视图在 /all（数据范围不同，不复用同一方法）
    @GetMapping
    @RequirePerm("team:support:ticket:view")
    public PageResult<TicketVO> list(@RequestParam(required = false) String status,
                                     @RequestParam(required = false) String category,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return ticketService.myTickets(status, category, page, size <= 0 ? 20 : Math.min(size, 100));
    }

    // 详情租户与客服共用：Service 按主体类型决定查询范围与是否过滤内部备注
    @GetMapping("/{id}")
    @RequirePerm(value = {"team:support:ticket:view", "platform:ticket:view"},
            logical = RequirePerm.Logical.OR)
    public TicketVO detail(@PathVariable Long id) {
        return ticketService.detail(id);
    }

    // 客户追加回复；客服也可在平台侧回复（PlatformTicketController）
    @PostMapping("/{id}/replies")
    @RequirePerm("team:support:ticket:view")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketReplyVO reply(@PathVariable Long id, @Valid @RequestBody TicketReplyDTO dto) {
        return ticketService.reply(id, dto);
    }

    // BOSS 关闭自己的工单；关闭即归档，不物理删除
    @PostMapping("/{id}/tenant-close")
    @RequirePerm("team:support:ticket:view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@PathVariable Long id, @RequestBody(required = false) TicketCloseDTO dto) {
        ticketService.closeByTenant(id, dto == null ? new TicketCloseDTO() : dto);
    }
}
