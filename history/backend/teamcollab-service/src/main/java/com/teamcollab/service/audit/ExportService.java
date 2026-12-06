package com.teamcollab.service.audit;

import com.teamcollab.dto.ExportCreateDTO;
import com.teamcollab.result.PageResult;
import com.teamcollab.vo.ExportTaskVO;

// 导出中心。
// 全部异步：POST 只落任务并写 outbox，返回 202 + taskId；
// 执行在 MQ 消费里完成，完成后写通知，前端轮询状态或收推送。
// 三条约束：
//   1) 单次上限 10 万行，超了提示缩小范围（跑一次导出把库拖垮不划算）
//   2) 文件 7 天过期，下载走 5 分钟签名 URL
//   3) 导出动作写 operation_log（谁在什么时候导走了什么）
public interface ExportService {

    ExportTaskVO create(ExportCreateDTO dto);

    PageResult<ExportTaskVO> myExports(int page, int size);

    ExportTaskVO detail(Long id);

    // 5 分钟有效的下载地址；文件过期或任务未完成直接 409
    String downloadUrl(Long id);

    // 执行导出（由 ExportRunListener 调用）
    void execute(String taskNo);

    // 过期清理（定时任务调用），返回处理条数
    int expireTasks();
}
