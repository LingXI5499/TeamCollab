# 线 3 前端开发清单（商业与协作）

> 本文档记录线 3 前端页面的**页面清单、路由、权限码、接口映射与当前状态**，
> 与 `docs/api-design.md`（接口契约）、`docs/dev-plan/line3-billing-collab.md`（后端验收）配套看。
> 交互基线：`prototype/team-admin.html`（团队后台，含 chat/billing/notifications/audit）、
> `prototype/admin.html`（平台后台，含 plans/orders/tenants/audit）、
> `prototype/collab.html`（文件/文档的设计说明，非高保真 UI）。

## 1. 已完成的页面

| 页面 | 路由 | 文件 | 权限码 | 对应后端 |
| --- | --- | --- | --- | --- |
| 套餐与账单 | `/billing` | `views/billing/BillingHome.vue` | `team:billing:view` | §5.2、§12.1 |
| ├ 套餐与价格 | Tab | `views/billing/PlanSection.vue` | 同上 | `GET /billing/plans` |
| ├ 下单弹窗 | 弹窗 | `views/billing/OrderCreateDialog.vue` | `team:billing:pay` | `POST /billing/orders` |
| ├ 我的订单 | Tab | `views/billing/OrderSection.vue` | `team:billing:view` | `GET /billing/orders` |
| ├ 申请退款 | 弹窗 | `views/billing/RefundApplyDialog.vue` | `team:billing:pay` | `GET /refunds/refundable`、`POST /refunds` |
| ├ 退款进度 | Tab | `views/billing/RefundSection.vue` | `team:billing:view` | `GET /billing/refunds` |
| └ 我的发票 | Tab | `views/billing/InvoiceSection.vue` | `team:billing:view` | `GET /billing/invoices` |
| 客服工单 | `/support` | `views/support/SupportHome.vue` | `team:support:ticket:*`、`team:settings:edit` | §7、§12.3 |
| 团队群聊 | `/chat` | `views/chat/ChatRoom.vue` | `project:chat:view` | §6.1、§13.1 |
| 项目文件 | `/files` | `views/file/FileLibrary.vue` | `project:file:view` | §6.2、§12.4 |
| 通知中心 | `/notices` | `views/notification/NoticeCenter.vue` | 登录即可 | §7、§12.3 |
| 平台退款工作台 | `/platform/refunds` | `views/platform/RefundWorkbench.vue` | `platform:order:view` + `refund:review` / `refund:approve` | §8.2 |
| 团队审计 | `/audit` | `views/audit/AuditLogList.vue` | `team:audit:view` | §8.4、§12.3 |
| 平台审计 | `/platform/audit` | 同上（`props.platform = true`） | `platform:audit:view` | §8.4 |
| 导出中心 | `/exports` | `views/export/ExportCenter.vue` | `team:audit:view` | §12.3 |
| 协作文档库 | `/docs` | `views/doc/DocLibrary.vue` | `project:doc:view` | §6.1 |
| 平台套餐维护 | `/platform/plans` | `views/platform/PlansManage.vue` | `platform:plan:view` / `manage` | §8.1 |
| 平台订单运营 | `/platform/orders` | `views/platform/OrdersManage.vue` | `platform:order:view` / `manage` | §8.2 |
| 平台发票管理 | `/platform/invoices` | `views/platform/InvoicesManage.vue` | `platform:finance:invoice:*` | §8.3 |
| 平台对账 | `/platform/reconcile` | `views/platform/ReconcileWorkbench.vue` | `platform:order:manage` | §8.5 |
| 平台催收看板 | `/platform/dunning` | `views/platform/DunningBoard.vue` | `platform:order:view` / `manage` | §8.6 |
| 平台工单台 | `/platform/tickets` | `views/platform/PlatformTicketWorkbench.vue` | `platform:ticket:*` | §7 |

配套代码：

- `types/billing.d.ts`：账单域类型（与后端 VO 一一对应）
- `api/billing.ts` / `api/support.ts` / `api/chat.ts` / `api/file.ts` / `api/notice.ts`
- `utils/billingDict.ts`：状态字典 + 金额格式化（`money()` 统一两位小数与千分位）
- `composables/useChatSocket.ts`：WS 连接、心跳、指数退避重连、重连后自动补订阅

## 2. 待开发页面

线 3 的页面清单已全部交付。剩余工作集中在两类：

| 类别 | 内容 | 依赖 |
| --- | --- | --- |
| 协作增强 | 文档评论锚定到块（当前是整篇评论）、协同光标（awareness 协议）、Office 在线预览 | 服务端需支持 awareness 中继 / 接转换服务 |
| 平台增强 | 客服列表接口（当前分派需手填客服 ID）、跨租户钻取（从租户详情跳到该租户订单） | 线 1 的平台账号接口 |

## 3. 实现约定

1. **金额只做展示**：下单弹窗里的"预估应付"明确标注"以下单结果为准"，服务端会按套餐快照重算。
2. **幂等键由前端生成**：`OrderCreateDialog` 打开时生成一次 `idempotencyKey`，连点提交只会成一单。
3. **消息"我的"判定**：后端只返回 `senderId`（tenant_member id），前端没有成员表，
   因此用"本次会话发出的 messageId / clientMsgId"判定，避免误判他人消息；成员接口接入后改为按 id 比对。
4. **上传三步不可省**：哈希 → 秒传预检 → 取凭证 → PUT → 确认。少最后一步会出现孤儿文件。
5. **临时项目入口**：`/chat` 与 `/files` 需要 `projectId`，而项目列表接口属线 2，
   因此页面提供"输入项目 ID"的临时入口（写 `localStorage.tc.lastProjectId`），
   项目列表接口就绪后应改为项目选择器并删掉该入口。
6. **状态字典集中**：状态码→中文只允许在 `utils/billingDict.ts`、`api/support.ts` 里定义，
   页面不要各写一份 `switch`。

## 4. 验证方式

```bash
cd frontend
npm i                 # 首次
npx vue-tsc --noEmit  # 类型检查（CI 与 build 都会跑）
npm run build         # 生产构建
npm run dev           # 开发（/api 与 /ws 已配代理到 localhost:8080）
```

已知限制：

- 支付动作没有前端 SDK：订单建好后停在"待支付"，当前通过渠道对账或用例回调确认支付。
- 项目域权限码 `project:chat:*`、`project:file:*`、`project:doc:*` 尚未写入 `permission` 表，
  补齐前对应页面会 403（见 `docs/api-design.md §12.5`）。

## 5. 关键页面的业务约束（页面侧落实）

### 5.1 退款工作台 `/platform/refunds`

后端有两条硬约束，页面必须让用户在**点之前**就知道：

| 约束 | 页面表现 | 后端兜底 |
| --- | --- | --- |
| 初审人 ≠ 终审人 | 同一人时"终审"按钮替换为灰字 + tooltip，不给可点状态 | `409 终审人不能与初审人相同` + 数据库 CHECK |
| 终审金额只能下调 | `el-input-number` 的 `max` 绑定服务端算出的应退上限 | `409 退款金额不得超过上限` |
| 驳回必须写原因 | 表单校验拦截，且提示"客户可见" | 原因落 `reject_reason`，客户在"我的退款"看到 |
| 退款不可逆 | 终审通过弹二次确认框，写明"将回收客户权益" | 状态机只允许一次 |

### 5.2 审计与导出

- 审计日志**没有**删除/修改入口，页面不提供任何写操作。
- 导出必须二次确认（`confirm=true`），确认文案明确写出"导出动作本身也会被记入审计"。
- 导出中心只在存在 `PENDING/RUNNING` 任务时轮询（3 秒一次），跑完自动停止，不做空轮询。

## 6. 协作文档编辑器（Tiptap + Yjs）

新增依赖（`package.json`）：

```
@tiptap/vue-3 @tiptap/starter-kit @tiptap/pm @tiptap/extension-collaboration
yjs y-prosemirror
```

打包后 DocLibrary 单块约 422 kB（gzip 131 kB），已按路由懒加载，不影响其他页面首屏。

### 6.1 三条不能改坏的规则

1. **StarterKit 必须关掉 history**
   `StarterKit.configure({ history: false })`。Collaboration 扩展自带撤销栈，
   两个同时开会表现为"撤销跳回很远的旧状态"，极难排查。
2. **不要给 Editor 传 `content`**
   初始内容用 `prosemirrorJSONToYDoc(schema, json, 'default')` 灌进 Y.Doc，再挂编辑器。
   传了 `content` 会与 Yjs 片段叠加，出现两份正文。
3. **409 要重取版本再存**
   两个客户端都会自动保存，后保存的一方必然撞乐观锁。因为两边内容已由 CRDT 收敛，
   重取 `version` 再提交是安全的——这一步不做，第二个人之后的编辑全部存不进去。

### 6.2 已知限制

| 限制 | 原因 | 解除方式 |
| --- | --- | --- |
| 晚加入的协作者可能落后几秒 | 服务端是纯中继，不存 Yjs 快照；新连接以 REST 已落库内容为基准 | 服务端跑 Yjs（y-java / Node sidecar），或接 y-websocket 协议 |
| 没有协同光标 | awareness 需要独立的编码协议，中继层目前只透传二进制 update | 在中继层加 awareness 帧类型 + 前端接 `@tiptap/extension-collaboration-cursor` |
| 评论锚定整篇而非块 | 编辑器未把 blockId 暴露到 UI | 用 `editor.view.posAtDOM` 取块 ID，传给 `POST /comments` 的 `blockId` |
