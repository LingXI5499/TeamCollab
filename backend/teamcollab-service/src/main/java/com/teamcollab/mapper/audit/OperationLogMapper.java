package com.teamcollab.mapper.audit;

import com.teamcollab.pojo.entity.OperationLogEntity;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

// 操作/审计日志数据访问。SQL 见 resources/mapper/audit/OperationLogMapper.xml。
// 只提供 insert 与查询：审计记录不提供任何 update/delete 方法，
// 接口层也不给物理删改入口。
public interface OperationLogMapper {

    int insert(OperationLogEntity log);

    // 平台审计检索：tenant_id 可为空，所以条件是"给了才加"
    List<OperationLogEntity> selectPage(@Param("tenantId") Long tenantId,
                                        @Param("logType") String logType,
                                        @Param("action") String action,
                                        @Param("actorType") String actorType,
                                        @Param("actorId") Long actorId,
                                        @Param("from") LocalDateTime from,
                                        @Param("to") LocalDateTime to,
                                        @Param("offset") int offset,
                                        @Param("size") int size);

    long countPage(@Param("tenantId") Long tenantId,
                   @Param("logType") String logType,
                   @Param("action") String action,
                   @Param("actorType") String actorType,
                   @Param("actorId") Long actorId,
                   @Param("from") LocalDateTime from,
                   @Param("to") LocalDateTime to);
}
