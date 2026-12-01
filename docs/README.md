# TeamCollab 文档中心

> **当前开发基线：** [TeamCollab-开发规划-V1.2.html](TeamCollab-开发规划-V1.2.html)（单 HTML）。V1.1 已归档至 `99-archive/`。
> **V1.3 修订包（待评审）：** [v1.3/README.md](v1.3/README.md) — 把《业务闭环审查报告》的结论落成 10 个交付物（权限目录、状态机、迁移 SQL、模板 Schema、原型修改清单、验收用例等）；评审通过后再合并为 `TeamCollab-开发规划-V1.3.html`。
> **原型冻结：** [prototype/baseline.html](../prototype/baseline.html) — V1.3-final 开发交接页；后续开发以该页 + `docs/v1.3/` 为准。
> 历史资料统一放在 `99-archive/`，只读，不作为开发依据。

## 目录结构

```text
docs/
├── README.md                              # 本文件：文档索引与维护约定
├── TeamCollab-开发规划-V1.2.html           # 历史基线（角色 + 功能清单 + 流程 + 分工）
│
├── api-design.md                          # 接口契约（RESTful，10 组接口 + 7 个错误码）
├── engineering-skeleton.md                # 工程骨架与包结构约定（不含代码）
├── collaboration-design.md                # 协作域：群聊 / 上传制品 / 协作文档
├── index-design.md                        # 索引设计：300 个索引的用途与实测
├── runtime-verification.md                # 运行期实测：Redis 23 项 + Outbox 13 项
├── dev-plan/                              # 三人并行开发的任务与验收清单
│   ├── README.md                          # 总览：分配理由、阶段 0A/0B、里程碑
│   ├── line1-platform-rbac.md
│   ├── line2-delivery-core.md
│   └── line3-billing-collab.md
├── adr/                                   # 架构决策记录
├── v1.3/                                  # V1.3 修订包
├── reviews/                               # 审查报告（只读）
└── 99-archive/                            # 历史资料，只读
    ├── README.md
    ├── TeamCollab-开发规划-V1.1.html
    ├── asterway/01-prd/Asterway-Team-项目立项需求.md
    └── nexus/01-prd/Project-Nexus-产品需求分析-V0.1.md
```

## 五份必读（按顺序）

| 顺序 | 文档 | 回答什么问题 |
| --- | --- | --- |
| 1 | [engineering-skeleton.md](engineering-skeleton.md) | 代码放哪、分几层、谁能改哪些文件 |
| 2 | [api-design.md](api-design.md) | 接口叫什么、怎么调、出错返回什么 |
| 3 | [collaboration-design.md](collaboration-design.md) | 群聊怎么通、文件怎么存、文档怎么协同 |
| 4 | [index-design.md](index-design.md) | 每条索引为哪条查询存在、怎么验证有效 |
| 5 | [runtime-verification.md](runtime-verification.md) | 设计说的能力真的跑通了吗、哪些没测 |
| 6 | [dev-plan/](dev-plan/) | 三个人各自做什么、先后次序、怎么算做完了 |

数据库侧对应 `../database/`：`01-schema.sql`（DDL 是唯一真相）、`02-verify.sql`（75 项自检）、`03-seed.sql`（星舟科技实例）、`04-nosql.md`（Redis / MQ / Mongo / ES / 对象存储）。

> 旧版原型已于 2026-11-30 清理，当前原型统一以仓库根 `prototype/` 为准（四角色：登录 / 平台后台 / 团队后台 / 团队工作台）。

## 阅读顺序

1. **先读开发规划 HTML**：[TeamCollab-开发规划-V1.2.html](TeamCollab-开发规划-V1.2.html)
   - 01–06：定位（含客户/开发双视角）、核心模型、角色权限（四角色视角 + 项目级 RBAC）、项目模板、业务流程（C01–C06 + 五端页面地图）、功能模块与 FN 功能清单；
   - 07–09：技术架构、数据库、接口；
   - 10–13：六人分工、六周迭代、验收测试、风险边界。
2. **再看开发约定**：仓库根 [AGENTS.md](../AGENTS.md)（三 Maven 模块 + 项目级 RBAC + POM 规范）与 [skills/](../skills/README.md)。
3. **需要背景时看归档**：[99-archive/README.md](99-archive/README.md)
   - Asterway 立项需求：最早的团队协作方向起点；
   - Nexus PRD：早期 AI 原生工作台需求。

## 维护约定

- **唯一基线**：所有需求、角色、模板、接口、分工变更都改 `TeamCollab-开发规划-V1.2.html`，不再新增平行 Markdown。
- **技术基线**：JDK 17 + Spring Boot 3.5.16 + Spring Security 6.5 + MyBatis-Plus 3.5.7 + MySQL 8 + Redis 7 + RabbitMQ 3.13 + Vue 3.5 + Element Plus；不引入微服务。
- **版本号**：HTML 内维护“变更记录”；结构性变更 +0.1，纯文案修正不改版本。
- **接口同步**：接口变更必须同时更新 HTML 的“接口设计”章节与 OpenAPI 契约。
- **原型同步**：原型调整后在 HTML 的“页面地图 / 业务流程”对应位置补说明。
- **历史资料只读**：`99-archive/`、`reviews/` 不再修改；如需引用，在文档里注明“历史参考”。
- **索引同步**：新增或改动索引必须同时改 `database/01-schema.sql`（DDL）、`docs/index-design.md`（用途登记）、`database/02-verify.sql`（存在性检查）三处，缺一处视为未完成。
- **消息同步**：新增事件必须同时改 `04-nosql.md` §3.2（队列清单）、§3.3（信封字段）与 `engineering-skeleton.md`（listener 归属），不允许只在代码里发一个没登记的事件。
