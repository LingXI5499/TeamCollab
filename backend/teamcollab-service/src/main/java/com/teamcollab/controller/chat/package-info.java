/**
 * 群聊：频道、消息、已读游标；WS 接入在 websocket 包
 * <p>
 * HTTP 入口：只做参数校验与 DTO/VO 转换，不写业务逻辑。认证与权限由 Filter + 切面统一处理。
 * <p>
 * 归属：线 3
 */
package com.teamcollab.controller.chat;
