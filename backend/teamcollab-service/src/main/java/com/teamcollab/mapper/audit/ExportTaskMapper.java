package com.teamcollab.mapper.audit;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.ExportTaskEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 导出任务数据访问。SQL 见 resources/mapper/audit/ExportTaskMapper.xml。
// export_task.tenant_id 可为空（平台级导出），已在 ignore-tables 中声明，条件手工处理。
public interface ExportTaskMapper {

    int insert(ExportTaskEntity task);

    ExportTaskEntity selectByTaskNo(@Param("taskNo") String taskNo);

    ExportTaskEntity selectById(@Param("id") Long id);

    // 我的导出记录
    List<ExportTaskEntity> selectByRequester(@Param("requesterType") String requesterType,
                                             @Param("requesterId") Long requesterId,
                                             @Param("offset") int offset,
                                             @Param("size") int size);

    long countByRequester(@Param("requesterType") String requesterType,
                          @Param("requesterId") Long requesterId);

    // 抢占：PENDING → RUNNING，多实例不重复执行同一个导出
    int claim(@Param("id") Long id);

    int markSuccess(@Param("id") Long id,
                    @Param("fileKey") String fileKey,
                    @Param("fileSize") long fileSize,
                    @Param("rowCount") int rowCount,
                    @Param("expireAt") LocalDateTime expireAt);

    int markFailed(@Param("id") Long id, @Param("errorMsg") String errorMsg);

    // 过期清理：把超过保留期的任务置 EXPIRED（文件由存储层按需清理）
    @InterceptorIgnore(tenantLine = "true")
    int markExpired(@Param("now") LocalDateTime now);
}
