# 03 · 状态机与守卫

> 适用范围：V1.3 目标模型。所有状态字段用 `varchar` 存字符串，服务端只允许本文件的迁移；表外流转一律拒绝。
> 统一约定：
> - 非法流转返回 `40904`；涉及金额返回 `40911`；涉及双人返回 `40905`；涉及资格返回 `40912`。
> - 每次迁移写一条 `*_event` + 一条 `operation_log`；失败也写。
> - 写操作带 `version` 乐观锁；回调/重复提交按业务唯一键幂等。
> - 金额、时间、权益只认服务端；前端状态仅展示。

## 1. 租户：生命周期与计费状态必须拆开

### 1.1 `tenant.lifecycle_stage`

| 当前 | 事件 | 下一 | 守卫 | 副作用 | 错误码 |
| --- | --- | --- | --- | --- | --- |
| — | 提交开通申请 | APPLIED | 团队名/邮箱/套餐完整；无重复申请 | 写 `tenant_apply` | 40001 |
| APPLIED | 客服审核通过 | PROVISIONED | 申请单存在；套餐有效；审批人≠申请人 | 建 `tenant`、OWNER 账号、初始订阅快照、默认菜单/权限 | 40905 |
| APPLIED | 审核拒绝 | CLOSED | 原因必填 | 写申请结果、通知 | 40001 |
| PROVISIONED | OWNER 激活 | ACTIVATED | 邀请未过期；设置密码 + 2FA | 写 `sys_user` 密码/2FA；写 `login_log` | 40906 |
| PROVISIONED | 30 天未激活 | CLOSED | 无 | 释放租户编号？保留只读 | — |
| ACTIVATED | 完成初始化 | INITIALIZED | 团队资料/成员/默认模板/规则确认 | 写初始化进度；可跳过项写审计 | — |
| INITIALIZED | 建首个项目或明确暂不建 | ACTIVE | 项目创建成功或勾选“暂不建” | 写 `first_project_at` | — |
| ACTIVE | OWNER + 超管确认注销 | CLOSED | 欠费结清、数据导出完成、二次确认 | 只读归档 30 天；停用所有账号 | 40906 |

### 1.2 `tenant.billing_status`

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 试用开通 | TRIAL | Starter/Team 试用；同一域名只能一次 | 写订阅快照，`trial_end` |
| TRIAL | 支付成功 | ACTIVE | 订单 EFFECTIVE | 写订阅快照，更新套餐/席位 |
| TRIAL | 试用到期未付 | CANCELLED | 到期日 | 降级只读/停用 |
| ACTIVE | 到期未续 | PAST_DUE | 到期日 | 可读写 15 天；横幅提醒；客服待办 |
| PAST_DUE | 补缴成功 | ACTIVE | 订单 EFFECTIVE | 恢复权益；不清数据 |
| PAST_DUE | 第 16 天 | SUSPENDED | 仍未支付 | 只读/可导出；禁止新建任务/项目/成员 |
| SUSPENDED | 补缴成功 | ACTIVE | 订单 EFFECTIVE | 恢复；原数据/权限不变 |
| SUSPENDED | 第 90 天 | CANCELLED | 注销审批通过 | 进入 CLOSED 流程；数据保留 30 天 |
| 任意 | 人工终止 | CANCELLED | 超管双人复核 | 写审计；退款按 05 章 |

> `lifecycle_stage` 与 `billing_status` 正交：一个租户可以 `ACTIVE + PAST_DUE`，也可以 `CLOSED + CANCELLED`。禁止再用一个 `status` 字段表达两件事。

## 2. 订阅订单 `subscription_order.status`

状态：`CREATED → PENDING → PAID → EFFECTIVE → REFUNDING → REFUNDED`，另有 `CLOSED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 创建订单 | CREATED | 套餐有效；金额服务端重算；`idempotency_key` 唯一 | 写订单/金额快照/`order_event` |
| CREATED | 发起支付 | PENDING | 应付 > 0；渠道可用 | 调渠道预下单；写 `trade_no` |
| CREATED | 取消/24h 未发起 | CLOSED | — | 释放券锁定 |
| PENDING | 渠道回调验签成功 | PAID | 金额=应付；`(channel,trade_no)` 唯一；未处理过 | 写 `payment_notify`；冻结订单金额 |
| PENDING | 24h 未支付/用户取消 | CLOSED | — | 释放券；通知 |
| PAID | 权益授予成功 | EFFECTIVE | 本地事务成功；写 `tenant_subscription` | 刷新权益缓存；发 MQ；写发票待申请 |
| PAID | 权益授予失败 | PAID | `grant_status=RETRY`；重试 ≤3 | 写失败原因；告警客服；不重复扣款 |
| EFFECTIVE | 退款终审通过 | REFUNDING | 退款单 APPROVED | 冻结续费/升级/增购 |
| PAID | 未生效异常，全额退款 | REFUNDING | 退款单 APPROVED；`grant_status=FAILED` | 同上 |
| REFUNDING | 退款回调成功 | REFUNDED | `refund_no` 幂等；金额一致 | 回收权益；红冲发票；写审计 |
| REFUNDING | 退款驳回/渠道失败 | EFFECTIVE | 驳回/失败原因 | 解冻；失败可重试 |

**订单类型**：`NEW / RENEW / SEAT_EXPAND / UPGRADE / DOWNGRADE`。
**金额快照**：`subtotal / plan_discount / coupon_amount / tax_amount / payable / currency / billing_months / plan_version / seat_unit_price / extra_seat_count`，下单后不可改。
**发票状态不得进入订单状态机**；订单只有 7 态，开票看 `invoice.status`。

## 3. 退款 `refund_order.status`

状态：`APPLIED → REVIEWING → APPROVED → REFUNDING → REFUNDED`，分支 `REJECTED / FAILED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 租户/客服提交 | APPLIED | 订单 EFFECTIVE/PAID；服务期未结束；原因必填；同单无进行中退款 | 写 `refund_order`、`refund_event`；冻结订单 |
| APPLIED | 客服受理 | REVIEWING | 申请人≠初审人；客服有 `refund:review` | 写初审人/时间 |
| REVIEWING | 客服初审通过 | REVIEWING | 事实核验完成（订单/凭证/使用情况） | 记录初审意见；转超管 |
| REVIEWING | 超管终审通过 | APPROVED | 终审人≠初审人；金额=服务端重算；已开票先红冲 | 锁定金额；写终审人/时间 |
| REVIEWING | 驳回 | REJECTED | 原因必填 | 解冻；通知申请人；可重新申请 |
| APPROVED | 发起渠道退款 | REFUNDING | 渠道可用；退款流水号唯一 | 调渠道；写 `refund_notify` 待回调 |
| REFUNDING | 回调成功 | REFUNDED | `(channel,refund_trade_no)` 幂等；金额一致 | 回收权益；红冲发票；写审计；通知 |
| REFUNDING | 渠道失败 | FAILED | 失败原因 | 保留流水；可重试 ≤3 |
| FAILED | 重试 | REFUNDING | 重试次数 <3 | 重新调渠道 |

**数据库兜底**：`active_slot` 生成列（APPLIED/REVIEWING/APPROVED/REFUNDING 时为 1，否则 NULL）+ `UNIQUE(order_no, active_slot)`，防同单并发两笔退款；`CHECK(reviewer_id <> approver_id)`。
**资格**：已支付/已生效、服务期未结束、未全额退、已开票先红冲、券不退、渠道手续费按合同；使用超过 80% 原则不退，超管特批要写原因。

## 4. 发票 `invoice.status`

状态：`PENDING → ISSUED → RED / VOID`，分支 `REJECTED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 租户/客服申请 | PENDING | 订单已支付；金额≤可开票金额；抬头/税号完整 | 写申请；通知 |
| PENDING | 开票成功 | ISSUED | 发票号唯一；税务信息有效 | 写 `invoice_no/pdf_key/issued_at`；邮件 |
| PENDING | 信息有误 | REJECTED | 原因必填 | 通知补正 |
| ISSUED | 退款红冲 | RED | 关联退款单 REFUNDED/APPROVED；金额≤原票 | 生成红字发票；`red_of_invoice_id`；税额冲减 |
| ISSUED | 作废 | VOID | 未交付/未认证；原因必填 | 保留原票；写审计 |

**规则**：一个订单可有多张票（多次开票/红冲），但 `invoice_no` 唯一；红冲必须引用原票；发票金额不得超过订单实付−已退。

## 5. 任务 `task.status`

状态：`TODO / DOING / BLOCKED / SUBMITTED / DONE / REJECTED / REOPENED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| TODO | 负责人开始 | DOING | 负责人本人 | 写 `task_event`；通知关注人 |
| TODO/DOING | 标记阻塞 | BLOCKED | 原因必填 | 写阻塞原因/时间；通知项目负责人 |
| BLOCKED | 解除阻塞 | DOING | 解除原因必填 | 清阻塞字段；写事件 |
| DOING/REOPENED | 提交完成 | SUBMITTED | 负责人本人；全部必选条件已勾选；`version` 匹配 | 写 `submitted_at`；通知验收人 |
| SUBMITTED | 验收通过 | DONE | 验收人=项目/阶段负责人；验收人≠创建人/提交人；`version` 匹配 | 写 `verified_at`；写事件；通知 |
| SUBMITTED | 退回 | REJECTED | 原因必填；验收人权限 | 写退回原因；通知负责人 |
| REJECTED | 重新开始 | DOING | 负责人本人 | 保留退回原因；写事件 |
| DONE | 重开 | REOPENED | 项目负责人/管理员；原因必填 | 重置全部完成条件；写事件 |
| REOPENED | 开始 | DOING | 负责人本人 | — |

**硬约束**：唯一负责人；至少 1 条必选条件；未满足禁止提交；不可自验；`DONE` 后不可直接改，必须重开；所有迁移写 `task_event`。
**状态命名**：统一用 `SUBMITTED`，不再用 `IN_REVIEW`/`待确认`；`BLOCKED` 不再借用 `DOING`。

## 6. 阶段 `project_phase`

状态：`PENDING → DOING → SUBMITTED → DONE`，驳回回 `DOING`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| PENDING | 开始阶段 | DOING | 上一阶段 DONE（门禁开启时）；有负责人 | 写 `phase_event`；项目进度重算 |
| DOING | 提交验收 | SUBMITTED | 本阶段任务全部 DONE；无 BLOCKED；申请人=阶段/项目负责人 | 写 `phase_acceptance` |
| SUBMITTED | 验收通过 | DONE | 项目负责人确认；验收人≠申请人 | 写验收结论；通知；解锁下一阶段 |
| SUBMITTED | 退回 | DOING | 原因必填 | 写退回原因；通知 |
| DONE | 项目归档 | DONE | 所有阶段 DONE | 项目只读 |

## 7. 项目申请 `project_apply.status`

`PENDING → APPROVED / REJECTED / CANCELLED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 成员/负责人提交 | PENDING | goal 20–500 字；模板已发布；成员在团队内 | 写申请；通知审批人 |
| PENDING | 组长/管理员通过 | APPROVED | 审批人≠申请人；席位/项目配额足够 | 本地事务建 `project`；申请人=项目负责人；写审计 |
| PENDING | 驳回 | REJECTED | 原因必填 | 通知；可修改重提 |
| PENDING | 申请人撤回 | CANCELLED | 未审批 | 写事件 |

## 8. 任务延期 `task_delay_apply.status`

`PENDING → APPROVED / REJECTED / CANCELLED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 负责人/管理员提交 | PENDING | 原因必填；新截止>原截止；单次≤7 天；累计≤2 次 | 写申请；通知审批人 |
| PENDING | 审批通过 | APPROVED | 审批人≠申请人；申请人=负责人时审批人≥管理员 | 改 `task.due_date`；写 `task_event`；通知协作者 |
| PENDING | 驳回 | REJECTED | 原因必填 | 通知；保留原截止 |
| PENDING | 撤回 | CANCELLED | 未审批 | 写事件 |

## 9. 客服工单 `support_ticket.status`

`OPEN → PROCESSING → WAITING → RESOLVED → CLOSED`，可 `RESOLVED → OPEN` 重开。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 租户/客服提交 | OPEN | 标题/描述/分类完整；租户存在 | 写工单；按优先级算 `resolve_due_at`；通知客服 |
| OPEN | 客服接单 | PROCESSING | 客服有 `support:ticket:manage` | 写 `assignee_id/first_response_at`；启动 SLA |
| PROCESSING | 等租户补充 | WAITING | 已发回复 | 暂停解决计时 |
| WAITING | 租户回复 | PROCESSING | 有租户回复 | 恢复计时 |
| PROCESSING/WAITING | 标记解决 | RESOLVED | 解决说明必填 | 写 `resolve_time`；邀请 CSAT |
| RESOLVED | 租户确认/7 天自动 | CLOSED | — | 写 `close_time`；归档 |
| RESOLVED | 租户重开 | OPEN | 7 天内；原因必填 | 清解决信息；重新计时 |

**SLA**：首响目标按优先级（URGENT 30m / HIGH 2h / NORMAL 8h / LOW 24h）；解决目标（URGENT 4h / HIGH 8h / NORMAL 24h / LOW 72h）；超时 `sla_status=OVERDUE`，通知客服主管/超管；客服不能改优先级来规避 SLA。

## 10. 客服只读授权 `support_grant.status`

`REQUESTED → APPROVED → ACTIVE → EXPIRED / REVOKED`，分支 `REJECTED`。

| 当前 | 事件 | 下一 | 守卫 | 副作用 |
| --- | --- | --- | --- | --- |
| — | 客服申请 | REQUESTED | 工单存在；scope 只读；窗口≤24h；原因必填 | 写申请；通知租户 OWNER/ADMIN |
| REQUESTED | 租户批准 | APPROVED | 审批人=租户 OWNER/ADMIN；审批人≠申请人；租户匹配 | 写 `approved_by/at`；写 Redis `tc:grant:{id}` TTL |
| REQUESTED | 租户拒绝 | REJECTED | 原因必填 | 通知客服；写审计 |
| APPROVED | 到达生效时间 | ACTIVE | 当前时间≥effective_from | 授权生效；审计 |
| ACTIVE | 到期 | EXPIRED | 当前时间≥effective_to | Redis 自动过期；定时任务兜底 |
| ACTIVE | 租户撤销 | REVOKED | 租户 OWNER/ADMIN | 删 Redis；写审计 |
| APPROVED | 生效前撤销 | REVOKED | 租户 OWNER/ADMIN | 写审计 |

**硬约束**：scope 只能是 `project:view / task:view / plan:view / comment:view / audit:view` 等只读码；不能包含 `*:manage / *:delete / billing:* / platform:*`；超管也不能绕过租户授权直接看正文。

## 11. 订阅权益快照（非状态机，版本链）

`tenant_subscription` 不原地改，append-only：

| 字段 | 说明 |
| --- | --- |
| `tenant_id + seq` | 唯一；seq 递增 |
| `prev_id` | 上一条快照，退款回退用 |
| `source_order_no` | 哪笔订单产生 |
| `plan_code / plan_version` | 套餐与版本 |
| `seat_limit / project_limit / feature_json` | 权益快照 |
| `period_start / period_end` | 服务期 |
| `status` | ACTIVE / SUPERSEDED / REVOKED |

规则：
- 支付成功：追加 ACTIVE，旧快照置 SUPERSEDED。
- 续费：追加新周期快照，权益可不变。
- 升级：追加新套餐快照，`period` 不变。
- 降级：下一周期追加；当前周期不降。
- 退款：追加“回退快照”（`prev_id` 指向退款前一条）；无上一条则 Starter；释放超出席位。
- 到期/逾期：不改快照，改 `billing_status`；快照仍保留历史。

## 12. 错误码补充

| 码 | 含义 | 场景 |
| --- | --- | --- |
| 40904 | 状态机不允许 | 任意非法迁移 |
| 40905 | 审批人=申请人/验收人=提交人 | 自批/自验 |
| 40906 | 超出次数/时限 | 延期>2 次、授权>24h、重试>3 |
| 40910 | 订单状态不允许 | 已关闭订单支付/退款 |
| 40911 | 金额不一致 | 回调金额≠应付、退款>实付 |
| 40912 | 退款/开票资格不足 | 未生效、已全额退、超 80% |
| 40913 | 券不可用 | 过期/不适用/已用/并发失败 |
| 40914 | 权益授予失败 | 订阅快照写入失败 |
| 40915 | 已有进行中退款 | 同单并发退款 |
