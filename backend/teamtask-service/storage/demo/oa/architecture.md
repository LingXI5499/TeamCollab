# 系统架构说明

- 后端：Spring Boot 3 + MyBatis-Plus + MySQL 8 + Redis + WebSocket。
- 前端：Vue 3 + Element Plus。
- 小程序：uni-app（Vue 3）。
- 多租户：共享库 + tenant_id 行级隔离，MyBatis-Plus 租户拦截器自动拼接条件。
- 实时消息：REST 发送消息，WebSocket 下行推送。
