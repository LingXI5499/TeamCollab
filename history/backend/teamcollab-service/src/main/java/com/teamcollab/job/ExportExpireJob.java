package com.teamcollab.job;

import com.teamcollab.service.audit.ExportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 导出文件过期清理：每天凌晨把超过 7 天的任务置 EXPIRED。
// 只改状态不删对象：对象存储的生命周期策略负责真正删除，应用层删存储容易出错。
@Component
public class ExportExpireJob {

    private static final Logger log = LoggerFactory.getLogger(ExportExpireJob.class);

    private final ExportService exportService;

    public ExportExpireJob(ExportService exportService) {
        this.exportService = exportService;
    }

    @Scheduled(cron = "0 10 2 * * ?")
    public void expire() {
        try {
            int handled = exportService.expireTasks();
            if (handled > 0) {
                log.info("导出文件过期标记 {} 条", handled);
            }
        } catch (Exception e) {
            log.error("导出文件过期扫描失败", e);
        }
    }
}
