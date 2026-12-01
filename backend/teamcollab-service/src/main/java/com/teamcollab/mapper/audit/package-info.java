/**
 * 审计：操作日志查询与导出（写入由 AuditLog 切面统一做）
 * <p>
 * 数据访问：接口只声明方法，SQL 一律写在 resources/mapper/audit/ 下的 XML（禁止注解 SQL）。
 * <p>
 * 归属：线 3
 */
package com.teamcollab.mapper.audit;
