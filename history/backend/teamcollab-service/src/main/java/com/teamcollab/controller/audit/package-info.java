/**
 * 审计：操作日志查询与导出（写入由 AuditLog 切面统一做）
 * <p>
 * HTTP 入口：只做参数校验与 DTO/VO 转换，不写业务逻辑。认证与权限由 Filter + 切面统一处理。
 * <p>
 * 归属：线 3
 */
package com.teamcollab.controller.audit;
