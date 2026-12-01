/**
 * 认证：注册、登录、会话跟踪、验证码、改密、TOTP
 * <p>
 * HTTP 入口：只做参数校验与 DTO/VO 转换，不写业务逻辑。认证与权限由 Filter + 切面统一处理。
 * <p>
 * 归属：线 1
 */
package com.teamcollab.controller.auth;
