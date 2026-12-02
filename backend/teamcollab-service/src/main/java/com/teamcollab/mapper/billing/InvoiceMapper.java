package com.teamcollab.mapper.billing;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.teamcollab.pojo.entity.InvoiceEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 发票数据访问。SQL 见 resources/mapper/billing/InvoiceMapper.xml。
// 一张订单同时只能有一张有效发票：uk_order_active(order_no, active_slot) 兜底，
// 所以"开票"直接插入，重复时捕获唯一键冲突转 409，不做"先查再插"（并发挡不住）。
public interface InvoiceMapper {

    int insert(InvoiceEntity invoice);

    InvoiceEntity selectById(@Param("id") Long id);

    // 平台域按主键查（客服/超管跨租户处理时没有租户上下文）
    @InterceptorIgnore(tenantLine = "true")
    InvoiceEntity selectByIdAcrossTenant(@Param("id") Long id);

    // 某订单当前的有效票（PENDING/ISSUED）
    List<InvoiceEntity> selectActiveByOrderNo(@Param("orderNo") String orderNo);

    // 租户自己的发票列表
    List<InvoiceEntity> selectPage(@Param("status") String status,
                                   @Param("offset") int offset,
                                   @Param("size") int size);

    long countPage(@Param("status") String status);

    // 平台发票列表：跨租户
    @InterceptorIgnore(tenantLine = "true")
    List<InvoiceEntity> selectPlatformPage(@Param("tenantId") Long tenantId,
                                           @Param("orderNo") String orderNo,
                                           @Param("status") String status,
                                           @Param("offset") int offset,
                                           @Param("size") int size);

    @InterceptorIgnore(tenantLine = "true")
    long countPlatformPage(@Param("tenantId") Long tenantId,
                           @Param("orderNo") String orderNo,
                           @Param("status") String status);

    // 开具：PENDING → ISSUED，写发票号与开具时间
    int markIssued(@Param("id") Long id,
                   @Param("invoiceNo") String invoiceNo,
                   @Param("issuedTime") java.time.LocalDateTime issuedTime);

    // 作废：原票置 VOID（不占 active_slot，之后可再开一张）
    int markVoid(@Param("id") Long id);
}
