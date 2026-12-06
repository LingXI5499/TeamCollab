package com.teamcollab.job;

import com.teamcollab.service.billing.DunningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 催收扫描任务：每分钟扫一次到期任务。
//
// 为什么不用延迟队列：运营需要"这次先别催"、需要改期、需要跳过，
// 延迟队列里的消息改不了；扫表的代价是精度只到分钟，对催收完全够用。
// 多实例并发：靠 dunning_task 的 claim（PENDING → RUNNING）抢占，不会重复发。
@Component
public class DunningScanJob {

    private static final Logger log = LoggerFactory.getLogger(DunningScanJob.class);

    private final DunningService dunningService;

    public DunningScanJob(DunningService dunningService) {
        this.dunningService = dunningService;
    }

    // 每分钟执行；initialDelay 30 秒，避开应用启动时的依赖初始化
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void scan() {
        try {
            int handled = dunningService.scanDue();
            if (handled > 0) {
                log.info("催收扫描处理 {} 条任务", handled);
            }
        } catch (Exception e) {
            // 调度方法不能让异常逃出去，否则整个定时任务会被停掉
            log.error("催收扫描失败", e);
        }
    }
}
