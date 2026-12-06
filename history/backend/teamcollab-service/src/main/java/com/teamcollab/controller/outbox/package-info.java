/**
 * 事务消息：事件写入与投递（阶段 0 已交付，各线只管调用）
 * <p>
 * HTTP 入口：只做参数校验与 DTO/VO 转换，不写业务逻辑。认证与权限由 Filter + 切面统一处理。
 * <p>
 * 归属：阶段 0
 */
package com.teamcollab.controller.outbox;
