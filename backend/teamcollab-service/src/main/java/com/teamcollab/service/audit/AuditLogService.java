package com.teamcollab.service.audit;

import com.teamcollab.result.PageResult;
import com.teamcollab.vo.OperationLogVO;

import java.time.LocalDateTime;

// 审计服务。
// 一本账承担 审计 / 登录 / 安全 / 操作 四类留痕，只追加：
//   - 没有任何修改或删除方法（接口层面就堵死）
//   - 敏感字段（手机号、身份证）写库前脱敏
// 业务侧调用 {@link #success} / {@link #failure} 即可，不必关心 IP 与 traceId 怎么取。
public interface AuditLogService {

    // 以当前登录主体记一条成功操作
    void success(String action, String objectType, Long objectId, String remark);

    // 以当前登录主体记一条失败/拒绝操作（越权、状态冲突都要留痕）
    void failure(String action, String objectType, Long objectId, String reason);

    // 无登录态场景（Job / MQ 消费）显式指定主体
    void record(String logType, String actorType, Long actorId, Long tenantId,
                String action, String objectType, Long objectId,
                String result, String remark);

    // 审计检索（平台看全部，租户只看自己）
    PageResult<OperationLogVO> query(Long tenantId, String logType, String action,
                                     String actorType, Long actorId,
                                     LocalDateTime from, LocalDateTime to,
                                     int page, int size);
}
