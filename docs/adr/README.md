# 架构决策记录（ADR）

> 每个决策一个文件：`ADR-00X-标题.md`；本页只做索引与模板。
> 规则：决策一旦接受，不原地改；要改就新增一条并标“Supersedes ADR-00X”。

## 索引

| 编号 | 决策 | 状态 | 关联 |
| --- | --- | --- | --- |
| ADR-001 | 全局用户 + 租户成员两层身份 | 提议 | V1.3 迁移 `sys_user`、`tenant_member.user_id` |
| ADR-002 | 全局权限目录 + 项目角色授权（不按项目复制权限点） | 提议 | `permission`、`project_role_permission.perm_code` |
| ADR-003 | 项目结构模板与角色治理模板分离 + 双快照 | 提议 | `project_template`、`role_template`、`project.role_policy_version` |
| ADR-004 | 订阅权益快照 append-only + 支付回调驱动 | 提议 | `tenant_subscription`、`payment_notify` |
| ADR-005 | V1 自研轻量计费；商业化再评估 Stripe/Chargebee/Lago | 提议 | `docs/v1.3/03-state-machines.md` |
| ADR-006 | 认证用 Spring Security + JJWT + TOTP 库；不自研 SSO | 提议 | `sys_user.two_factor_*` |
| ADR-007 | IM 不自研；优先通知/评论，群聊接腾讯云 IM/Mattermost | 提议 | V1.3 范围裁剪 |
| ADR-008 | 日志一本账两视图（操作/审计/登录同源） | 提议 | `operation_log`、`platform_audit_log` 视图 |

## 模板

```markdown
# ADR-00X · 标题

- 状态：提议 / 已接受 / 已废弃 / 被 ADR-00Y 取代
- 日期：YYYY-MM-DD
- 决策人：
- 关联：需求/表/接口/原型

## 背景
为什么现在必须做这个决策；不做的代价。

## 选项
A / B / C，各自代价。

## 决策
选哪个；一句话结论。

## 后果
正面/负面/需要补的动作；验收方式。

## 参考
官方文档/对标产品/内部数据。
```

## 维护

- 新增 ADR 时同步本索引；状态改为“已接受”需要产品/技术/测试至少两方签字。
- 与 `docs/v1.3/01-baseline-changes.md` 的 6 个决策冲突时，以 ADR 为准，并回写 01。
