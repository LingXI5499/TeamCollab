package com.teamcollab.mapper.billing;

import com.teamcollab.pojo.entity.PackagePlanEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 套餐数据访问。SQL 见 resources/mapper/billing/PackagePlanMapper.xml。
// package_plan 是平台级表（无 tenant_id），在 tenant.ignore-tables 里，不走自动租户隔离。
public interface PackagePlanMapper {

    // 取某编码的最新版本（版本号最大），用于"当前在售版本"
    PackagePlanEntity selectLatestByCode(@Param("planCode") String planCode);

    // 取指定版本，订单履约与对账按快照还原时用
    PackagePlanEntity selectByCodeAndVersion(@Param("planCode") String planCode,
                                             @Param("planVersion") int planVersion);

    PackagePlanEntity selectById(@Param("id") Long id);

    // 平台套餐列表：只列每个编码的最新版本，历史版本不干扰运营视线
    List<PackagePlanEntity> selectLatestList();

    // 某编码下的最大版本号，新增版本时 +1
    Integer selectMaxVersion(@Param("planCode") String planCode);

    int insert(PackagePlanEntity plan);

    // 只改权益字段，不动价格与版本
    int updateContent(PackagePlanEntity plan);

    // 把同一编码下其它上架版本下架：同一时刻只让一个版本在售
    int offlineOthers(@Param("planCode") String planCode, @Param("keepId") Long keepId);
}
