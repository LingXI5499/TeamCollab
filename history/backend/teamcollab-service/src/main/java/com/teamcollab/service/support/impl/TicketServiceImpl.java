package com.teamcollab.service.support.impl;

import com.teamcollab.context.LoginUser;
import com.teamcollab.context.TenantContext;
import com.teamcollab.context.UserContext;
import com.teamcollab.dto.TicketAssignDTO;
import com.teamcollab.dto.TicketCloseDTO;
import com.teamcollab.dto.TicketCreateDTO;
import com.teamcollab.dto.TicketReplyDTO;
import com.teamcollab.exception.BusinessException;
import com.teamcollab.mapper.support.SupportTicketMapper;
import com.teamcollab.mapper.support.SupportTicketReplyMapper;
import com.teamcollab.pojo.entity.SupportTicketEntity;
import com.teamcollab.pojo.entity.SupportTicketReplyEntity;
import com.teamcollab.result.PageResult;
import com.teamcollab.service.audit.AuditLogService;
import com.teamcollab.service.support.TicketService;
import com.teamcollab.utils.IdGenerator;
import com.teamcollab.vo.TicketReplyVO;
import com.teamcollab.vo.TicketVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 工单服务实现。
// 三个容易做错的地方：
//   1) 内部备注（is_internal=1）租户侧必须过滤——客服写给自己看的话不能让客户看到
//   2) 员工回复后状态要从 WAITING 回到 PROCESSING，否则看板永远是"等客户"
//   3) 首次响应时间只写一次，后到的小时数不能覆盖 SLA 计时
@Service
public class TicketServiceImpl implements TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketServiceImpl.class);

    // SLA 首次响应时限（小时）：按优先级定，URGENT 4 小时是硬要求
    private static final int SLA_HOURS_URGENT = 4;
    private static final int SLA_HOURS_HIGH = 8;
    private static final int SLA_HOURS_NORMAL = 24;
    private static final int SLA_HOURS_LOW = 48;

    // 超过这个小时数仍未响应就升级
    private static final int ESCALATE_HOURS = 4;

    private final SupportTicketMapper ticketMapper;
    private final SupportTicketReplyMapper replyMapper;
    private final AuditLogService auditLogService;
    private final IdGenerator idGenerator;

    public TicketServiceImpl(SupportTicketMapper ticketMapper,
                             SupportTicketReplyMapper replyMapper,
                             AuditLogService auditLogService,
                             IdGenerator idGenerator) {
        this.ticketMapper = ticketMapper;
        this.replyMapper = replyMapper;
        this.auditLogService = auditLogService;
        this.idGenerator = idGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVO create(TicketCreateDTO dto) {
        LoginUser user = UserContext.require();
        boolean platform = user.isPlatformAdmin();
        // 租户提交必须有租户；客服代建时租户来自当前上下文（客服台代填）
        Long tenantId = user.getTenantId();
        if (tenantId == null) {
            throw BusinessException.badRequest("缺少租户上下文，无法创建工单");
        }

        SupportTicketEntity ticket = new SupportTicketEntity();
        ticket.setId(idGenerator.nextId());
        ticket.setTenantId(tenantId);
        ticket.setTicketNo("TK-" + LocalDateTime.now().getYear() + "-" + Math.abs(idGenerator.nextId() % 1_000_000));
        ticket.setCategory(dto.getCategory());
        ticket.setTitle(dto.getTitle());
        ticket.setContent(dto.getContent());
        ticket.setPriority(dto.getPriority() == null ? "NORMAL" : dto.getPriority());
        ticket.setStatus("OPEN");
        ticket.setSubmitterType(platform ? "PLATFORM_ADMIN" : "TENANT_MEMBER");
        ticket.setSubmitterId(platform ? user.getPrincipalId() : user.getTenantMemberId());
        ticket.setNeedGrant(dto.getNeedGrant() == null ? 0 : dto.getNeedGrant());
        ticket.setRelatedOrderNo(dto.getRelatedOrderNo());
        ticket.setSlaStatus("NORMAL");
        ticket.setResolveDueAt(LocalDateTime.now().plusHours(slaHours(ticket.getPriority())));

        ticketMapper.insert(ticket);
        auditLogService.success("TICKET_CREATE", "TICKET", ticket.getId(),
                "提交工单 " + ticket.getTicketNo() + "：" + ticket.getTitle());
        return toVO(ticket, null);
    }

    @Override
    public PageResult<TicketVO> myTickets(String status, String category, int page, int size) {
        int offset = (page - 1) * size;
        List<SupportTicketEntity> rows = ticketMapper.selectPage(status, category, offset, size);
        long total = ticketMapper.countPage(status, category);
        return PageResult.of(page, size, total, toVOList(rows));
    }

    @Override
    public PageResult<TicketVO> platformTickets(Long tenantId, String status, String category,
                                                Long assigneeId, int page, int size) {
        int offset = (page - 1) * size;
        List<SupportTicketEntity> rows = ticketMapper.selectPlatformPage(tenantId, status, category,
                assigneeId, offset, size);
        long total = ticketMapper.countPlatformPage(tenantId, status, category, assigneeId);
        return PageResult.of(page, size, total, toVOList(rows));
    }

    @Override
    public TicketVO detail(Long id) {
        LoginUser user = UserContext.require();
        // 客服跨租户看，租户只看自己的（租户侧查询由拦截器保证隔离）
        SupportTicketEntity ticket = user.isPlatformAdmin()
                ? ticketMapper.selectByIdAcrossTenant(id)
                : ticketMapper.selectById(id);
        if (ticket == null) {
            throw BusinessException.notFound("工单不存在");
        }
        // 内部备注只有平台客服能看到
        List<SupportTicketReplyEntity> replies = replyMapper.selectByTicket(id, user.isPlatformAdmin());
        List<TicketReplyVO> replyVOs = new ArrayList<>(replies.size());
        for (SupportTicketReplyEntity reply : replies) {
            TicketReplyVO vo = new TicketReplyVO();
            BeanUtils.copyProperties(reply, vo);
            replyVOs.add(vo);
        }
        return toVO(ticket, replyVOs);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long id, TicketAssignDTO dto) {
        SupportTicketEntity ticket = requireAcrossTenant(id);
        int rows = ticketMapper.assign(id, dto.getAssigneeId());
        if (rows == 0) {
            throw BusinessException.conflict("工单已关闭，不能再分派");
        }
        auditLogService.success("TICKET_ASSIGN", "TICKET", id,
                "工单 " + ticket.getTicketNo() + " 分派给 " + dto.getAssigneeId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketReplyVO reply(Long id, TicketReplyDTO dto) {
        LoginUser user = UserContext.require();
        SupportTicketEntity ticket = user.isPlatformAdmin()
                ? requireAcrossTenant(id)
                : requireTenantScoped(id);
        if ("CLOSED".equals(ticket.getStatus())) {
            throw BusinessException.conflict("工单已关闭，请新建工单");
        }

        boolean internal = Boolean.TRUE.equals(dto.getIsInternal());
        if (internal && !user.isPlatformAdmin()) {
            throw BusinessException.forbidden("只有客服可以写内部备注");
        }

        // 平台回复要写租户表，先切到工单所属租户
        final SupportTicketReplyEntity[] holder = new SupportTicketReplyEntity[1];
        TenantContext.runAs(ticket.getTenantId(), () -> {
            SupportTicketReplyEntity reply = new SupportTicketReplyEntity();
            reply.setId(idGenerator.nextId());
            reply.setTenantId(ticket.getTenantId());
            reply.setTicketId(id);
            reply.setSenderType(user.isPlatformAdmin() ? "PLATFORM_ADMIN" : "TENANT_MEMBER");
            reply.setSenderId(user.isPlatformAdmin() ? user.getPrincipalId() : user.getTenantMemberId());
            reply.setContent(dto.getContent());
            reply.setIsInternal(internal ? 1 : 0);
            replyMapper.insert(reply);
            holder[0] = reply;

            if (user.isPlatformAdmin() && !internal) {
                // 客服对外回复：首次响应计时结束，状态推进到 PROCESSING
                ticketMapper.markFirstResponse(id, LocalDateTime.now());
                ticketMapper.updateStatus(id, "OPEN", "PROCESSING");
            } else if (!user.isPlatformAdmin()) {
                // 客户回复：等客户的状态回到处理中
                ticketMapper.updateStatus(id, "WAITING", "PROCESSING");
                ticketMapper.updateStatus(id, "RESOLVED", "PROCESSING");
            }
        });

        auditLogService.success("TICKET_REPLY", "TICKET", id, "工单 " + ticket.getTicketNo() + " 新增回复");
        TicketReplyVO vo = new TicketReplyVO();
        BeanUtils.copyProperties(holder[0], vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolve(Long id) {
        SupportTicketEntity ticket = requireAcrossTenant(id);
        int rows = ticketMapper.resolve(id, LocalDateTime.now());
        if (rows == 0) {
            throw BusinessException.conflict("当前状态不允许标记解决");
        }
        auditLogService.success("TICKET_RESOLVE", "TICKET", id, "工单 " + ticket.getTicketNo() + " 标记已解决");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id, TicketCloseDTO dto) {
        SupportTicketEntity ticket = requireAcrossTenant(id);
        LoginUser user = UserContext.require();
        Long closedBy = user.isPlatformAdmin() ? user.getPrincipalId() : user.getTenantMemberId();
        int rows = ticketMapper.close(id, dto.getCsat(), closedBy, LocalDateTime.now());
        if (rows == 0) {
            throw BusinessException.conflict("工单已关闭，无需重复操作");
        }
        auditLogService.success("TICKET_CLOSE", "TICKET", id,
                "工单 " + ticket.getTicketNo() + " 关闭，满意度 " + dto.getCsat());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeByTenant(Long id, TicketCloseDTO dto) {
        // 租户接口必须走租户过滤，不能复用 requireAcrossTenant，否则会绕过多租户边界
        SupportTicketEntity ticket = requireTenantScoped(id);
        LoginUser user = UserContext.require();
        if (ticket.getSubmitterId() != null && !ticket.getSubmitterId().equals(user.getTenantMemberId())) {
            throw BusinessException.forbidden("只能关闭自己提交的工单");
        }
        int rows = ticketMapper.close(id, dto.getCsat(), user.getTenantMemberId(), LocalDateTime.now());
        if (rows == 0) {
            throw BusinessException.conflict("工单已关闭，无需重复操作");
        }
        auditLogService.success("TICKET_CLOSE", "TICKET", id,
                "租户关闭工单 " + ticket.getTicketNo());
    }

    @Override
    public int escalateOverdue() {
        LocalDateTime deadline = LocalDateTime.now().minusHours(ESCALATE_HOURS);
        List<SupportTicketEntity> overdue = ticketMapper.selectNoResponseOverdue(deadline, 100);
        int handled = 0;
        for (SupportTicketEntity ticket : overdue) {
            // 升级对象（超管）在平台账号表里，本模块不直连，先只标逾期 + 写审计，
            // 客服台按 sla_status=OVERDUE 就能看到并人工接单
            int rows = ticketMapper.markSlaOverdue(ticket.getId(), null);
            if (rows > 0) {
                handled++;
                auditLogService.record("SECURITY", "SYSTEM", null, ticket.getTenantId(),
                        "TICKET_SLA_ESCALATE", "TICKET", ticket.getId(), "SUCCESS",
                        "工单 " + ticket.getTicketNo() + " 超过 " + ESCALATE_HOURS + " 小时未响应，标记逾期");
                log.warn("工单 {} 超时未响应，已标记 OVERDUE", ticket.getTicketNo());
            }
        }
        return handled;
    }

    private SupportTicketEntity requireAcrossTenant(Long id) {
        SupportTicketEntity ticket = ticketMapper.selectByIdAcrossTenant(id);
        if (ticket == null) {
            throw BusinessException.notFound("工单不存在");
        }
        return ticket;
    }

    private SupportTicketEntity requireTenantScoped(Long id) {
        SupportTicketEntity ticket = ticketMapper.selectById(id);
        if (ticket == null) {
            throw BusinessException.notFound("工单不存在");
        }
        return ticket;
    }

    private int slaHours(String priority) {
        if (priority == null) {
            return SLA_HOURS_NORMAL;
        }
        switch (priority) {
            case "URGENT":
                return SLA_HOURS_URGENT;
            case "HIGH":
                return SLA_HOURS_HIGH;
            case "LOW":
                return SLA_HOURS_LOW;
            default:
                return SLA_HOURS_NORMAL;
        }
    }

    private List<TicketVO> toVOList(List<SupportTicketEntity> rows) {
        List<TicketVO> items = new ArrayList<>(rows.size());
        for (SupportTicketEntity row : rows) {
            items.add(toVO(row, null));
        }
        return items;
    }

    private TicketVO toVO(SupportTicketEntity entity, List<TicketReplyVO> replies) {
        TicketVO vo = new TicketVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setReplies(replies);
        return vo;
    }
}
