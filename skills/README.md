# TeamCollab 项目技能库

本目录随仓库提交，为 AI 助手与开发者提供按任务加载的开发规范。与仓库根 `AGENTS.md` 配套使用：**架构与强制约定看 AGENTS.md，具体技术操作看本目录。**

## 技能清单

| 技能 | 用途 | 何时加载 |
| --- | --- | --- |
| [java-songshan-guidelines](java-songshan-guidelines/SKILL.md) | 嵩山版 Java 开发手册，按 7 维度拆分 | 写或审查 Java 代码、SQL、工程结构 |
| [springboot-backend](springboot-backend/SKILL.md) | 三模块完整包结构 + POM 版本规范 + Security/JWT/Redis/MQ | 后端任何功能开发、POM 调整 |
| [vue3-frontend](vue3-frontend/SKILL.md) | Vue 3.5 分包、英文语义化文件名（禁 index.vue/重名）、API 封装、四态交互 | 前端页面与组件开发 |
| [mysql-database](mysql-database/SKILL.md) | MySQL 8 建表、索引、SQL、ORM、多租户隔离 | 数据库设计与 SQL 编写 |
| [global-engineering](global-engineering/SKILL.md) | Git 提交、PR、先拉后改与冲突处理、架构权衡、需求评审、测试策略、环境交付 | 跨模块协作与工程决策 |
| [ui-design-taste](ui-design-taste/SKILL.md) | 去 AI 味 UI 设计：有主张的设计决策、anti-slop 清单、四态要求 | 页面设计、UI 评审、视觉优化 |
| [java-code-audit](java-code-audit/SKILL.md) | Java 代码审计（项目本地版），P0–P3 分级 | 代码评审与安全扫描 |

## 嵩山规约 7 维度

`java-songshan-guidelines/references/` 下按维度独立成文，按需读取，不必整体加载：

| 文件 | 覆盖内容 |
| --- | --- |
| 01-编程规约.md | 命名、常量、格式、OOP、日期、集合、并发、控制、注释、前后端 |
| 02-异常日志.md | 错误码、异常处理、日志规约 |
| 03-单元测试.md | AIR 原则、覆盖率、Mock、项目测试分层 |
| 04-安全规约.md | 越权、注入、脱敏、重放、密码 |
| 05-MySQL数据库.md | 建表、索引、SQL、ORM、多租户 |
| 06-工程结构.md | 分层、依赖、服务器、三模块包结构与 POM 落地 |
| 07-设计规约.md | 设计文档、UML、设计原则、项目设计落点 |

## 优先级

`用户明确要求` > `AGENTS.md` > `本技能库` > `嵩山手册原文`。
手册是 2020 年版，与 JDK 17 / Spring Boot 3.5 冲突时，按项目当前版本核对后取舍，并说明依据。

## 全局技能（本仓库外，已安装到 WorkBuddy）

- **Agentic Git 最佳实践**：commit trailer、原子提交、分支保护、worktree 并发隔离、PR 模板与验证证据。
- **Java 代码审计（市场版）**：安装被市场目录拒绝，改用本仓库的 `java-code-audit` 本地版。

## 维护

新增或修改技能时，同步更新本索引与 `AGENTS.md` 第五节的使用约定。
