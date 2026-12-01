package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.ReconDiffEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 对账差异池数据访问。差异只能"处理"（RESOLVED/IGNORED），不能删除。
public interface ReconDiffMapper {

    int insert(ReconDiffEntity diff);

    // 同一笔流水同一类差异只入池一次，避免每次对账都刷一条
    int countOpen(@Param("channel") String channel,
                  @Param("tradeNo") String tradeNo,
                  @Param("diffType") String diffType);

    List<ReconDiffEntity> selectPage(@Param("status") String status,
                                     @Param("channel") String channel,
                                     @Param("offset") int offset,
                                     @Param("size") int size);

    long countPageByCondition(@Param("status") String status,
                              @Param("channel") String channel);

    ReconDiffEntity selectById(@Param("id") Long id);

    // 处理差异：必须写处理人与说明
    int resolve(@Param("id") Long id,
                @Param("status") String status,
                @Param("resolvedBy") Long resolvedBy,
                @Param("remark") String remark);

    long countByStatus(@Param("status") String status);
}
