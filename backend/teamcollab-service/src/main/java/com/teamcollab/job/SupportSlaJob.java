package com.teamcollab.job;

import com.teamcollab.service.support.GrantService;
import com.teamcollab.service.support.TicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 客服 SLA 定时任务：工单超时升级 + 只读授权到期失效。
//
// 这两件事都靠"扫表"而不是延迟队列：
//   - 工单要能在看板上被人工接走，延迟队列里的消息看不见也改不了
//   - 授权到期必须落到 MySQL 状态，Redis TTL 只能兜运行时判定
@Component
public class SupportSlaJob {

    private static final Logger log = LoggerFactory.getLogger(SupportSlaJob.class);

    private final TicketService ticketService;
    private final GrantService grantService;

    public SupportSlaJob(TicketService ticketService, GrantService grantService) {
        this.ticketService = ticketService;
        this.grantService = grantService;
    }

    // 每 10 分钟扫一次：工单 4 小时未响应就标 OVERDUE
    @Scheduled(fixedDelay = 600_000, initialDelay = 60_000)
    public void escalateTickets() {
        try {
            int handled = ticketService.escalateOverdue();
            if (handled > 0) {
                log.warn("工单 SLA 升级 {} 条", handled);
            }
        } catch (Exception e) {
            log.error("工单 SLA 扫描失败", e);
        }
    }

    // 每 5 分钟扫一次：授权过期就置 EXPIRED
    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    public void expireGrants() {
        try {
            int handled = grantService.expireDue();
            if (handled > 0) {
                log.info("只读授权到期失效 {} 条", handled);
            }
        } catch (Exception e) {
            log.error("授权到期扫描失败", e);
        }
    }
}
