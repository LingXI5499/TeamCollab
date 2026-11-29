# TeamCollab 文档中心

> **当前开发基线：** [TeamCollab-开发规划-V1.1.html](TeamCollab-开发规划-V1.1.html)（单 HTML）。
> 历史资料统一放在 `99-archive/`，只读，不作为开发依据。

## 目录结构

```text
docs/
├── README.md                              # 本文件：文档索引与维护约定
├── TeamCollab-开发规划-V1.1.html           # 当前唯一基线（需求 + 设计 + 分工 + 迭代）
└── 99-archive/                            # 历史资料，只读
    ├── README.md                          # 归档说明
    ├── asterway/                          # 早期参考项目：立项需求 + 原型
    │   ├── 01-prd/Asterway-Team-项目立项需求.md
    │   └── 02-prototype/asterway-team-prototype.html
    ├── nexus/
    │   ├── 01-prd/Project-Nexus-产品需求分析-V0.1.md
    │   ├── 02-prototype/nexus-prototype.html
    │   ├── 02-prototype/启动原型.bat
    │   ├── 02-prototype/assets/
    │   └── 需求来源/AI原生多租户团队协作与知识工作台-需求分析-V0.1.html
    └── teamcollab-v1.0/
        └── TeamCollab-开发规划-V1.0.html
```

## 阅读顺序

1. **先读开发规划 HTML**：[TeamCollab-开发规划-V1.1.html](TeamCollab-开发规划-V1.1.html)
   - 01–06：定位（含客户/开发双视角）、核心模型、角色权限、项目模板、业务流程（含页面地图与追溯链）、功能模块；
   - 07–09：技术架构、数据库、接口；
   - 10–13：六人分工、六周迭代、验收测试、风险边界。
2. **需要背景时再看归档**：[99-archive/README.md](99-archive/README.md)
   - Asterway 立项需求与原型：最早的团队协作方向起点；
   - Nexus PRD、16 页原型、原始需求输入；
   - TeamCollab V1.0 规划，用于对比“固定角色 → 可配置 RBAC / 单场景 → 行业模板”的演进。

## 维护约定

- **唯一基线**：所有需求、角色、模板、接口、分工变更都改 `TeamCollab-开发规划-V1.1.html`，不再新增平行 Markdown。
- **技术基线**：JDK 17 + Spring Boot 3.5.15 + Spring Security 6.5 + MyBatis-Plus 3.5.x + MySQL 8 + Redis 7 + RabbitMQ 3.13 + Vue 3.5 + Element Plus；不引入微服务。
- **版本号**：HTML 内维护“变更记录”；结构性变更 +0.1，纯文案修正不改版本。
- **接口同步**：接口变更必须同时更新 HTML 的“接口设计”章节与 OpenAPI 契约。
- **原型同步**：原型调整后在 HTML 的“页面地图 / 业务流程”对应位置补说明。
- **历史资料只读**：`99-archive/` 不再修改；如需引用，在 HTML 里注明“历史参考”。
