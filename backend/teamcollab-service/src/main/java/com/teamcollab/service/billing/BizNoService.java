package com.teamcollab.service.billing;

// 业务单号生成。订单号 / 退款单号 / 差异单号 / 导出单号都走它。
// 格式：前缀-yyyyMMdd-6 位序号，例如 ORD-20261201-000038。
// 用 Redis 自增保证当天唯一；Redis 不可用时退化为雪花 ID 末尾 6 位并打日志告警，
// 保证"能下单"优先于"单号好看"。
public interface BizNoService {

    String nextOrderNo();

    String nextRefundNo();

    String nextDiffNo();

    String nextExportNo();

    String nextInvoiceNo();

    String nextDunningNo();

    // 通用入口：prefix 形如 ORD / RF / DIFF
    String next(String prefix);
}
