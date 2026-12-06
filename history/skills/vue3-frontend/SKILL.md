---
name: vue3-frontend
description: TeamCollab 前端开发技能。Vue 3.5 + <script setup> + Pinia + Vue Router + Element Plus 的开发与评审指引，含按功能模块分包、英文语义化文件名（禁止 index.vue / 重名）、API 封装、四态交互、权限按钮与视觉规范入口。
---

# Vue 3 前端开发（TeamCollab）

技术基线：Vue 3.5 + Vite + Pinia + Vue Router + Element Plus + axios。
**视觉风格遵循 `ui-design-taste`；业务语义与后端模块名对齐；最高约束见 `AGENTS.md`。**

## 一、目录组织：按功能模块分包（强制）

```
src/
├── api/                  # 按后端模块：auth.ts / rbac.ts / project.ts / task.ts ...
├── views/                # 页面，按业务域建目录，文件名英文语义化
│   ├── auth/LoginPage.vue
│   ├── project/ProjectList.vue / ProjectCreateWizard.vue / ProjectDetail.vue
│   └── task/TaskList.vue / TaskForm.vue / TaskDetail.vue
├── components/           # 跨模块复用组件；模块专用组件放 views/<模块>/components/
├── stores/               # Pinia：user.ts / permission.ts / tenant.ts / app.ts
├── router/               # 路由表 + 权限守卫
├── composables/          # useXxx 组合式函数，一个关注点一个文件
├── utils/                # 请求封装、格式化、校验
├── types/                # TS 类型：与后端 DTO/VO 对齐
└── styles/               # 主题变量、Element Plus 定制、全局样式
```

## 二、文件命名规范（强制，违反即打回）

1. **所有文件名用英文**，禁止中文、拼音。
2. **文件名必须准确体现该页面/组件的作用**，看到名字就知道它是什么：
   - 页面用业务名 + 页面角色后缀：`ProjectList.vue`、`ProjectCreateWizard.vue`、`TaskDetail.vue`、`TeamInitWizard.vue`、`PlatformTenantManage.vue`；
   - 组件用业务名：`TaskConditionEditor.vue`、`ProjectStatusTag.vue`；
   - api 用模块名：`project.ts`、`task.ts`；store 用领域名：`permission.ts`。
3. **绝对禁止 `index.vue` / `index.ts` / `main.vue` 等通用名**作为页面或组件文件名。
4. **整个项目不允许出现同名文件**（如两个 `List.vue`、两个 `Form.vue`）；即使在不同目录下也必须改名区分。
5. 路由组件命名与文件名一致，路由 `name` 用英文 PascalCase（如 `ProjectList`），与文件名保持一致。
6. 组件文件名 PascalCase，composable 文件 `use` 前缀 camelCase，工具文件 camelCase。

| 反例 | 正例 |
| --- | --- |
| `views/project/index.vue` | `views/project/ProjectList.vue` |
| `views/task/index.vue` | `views/task/TaskList.vue` |
| `components/List.vue`（多处同名） | `components/ProjectList.vue` + `components/TaskList.vue` |
| `views/creat.vue` | `views/project/ProjectCreateWizard.vue` |

## 三、组件编写约定

- 统一 `<script setup lang="ts">`，不用 Options API；Props / Emits 用 `defineProps` / `defineEmits` 显式类型声明，禁止 `any` 泛滥。
- 单个组件文件控制在 200 行以内；超过就抽 composable 或拆子组件（拆出的子组件也要遵守命名规范）。
- 局部状态用 `ref` / `reactive`，跨组件共享状态才进 Pinia；能用 computed 派生的不额外存状态。
- `v-if` 与 `v-for` 不在同一元素上；`v-for` 必须带 `:key`，用稳定业务 ID。
- `scoped` 样式默认开启；需要全局样式时明确说明原因。

## 四、API 请求层

- axios 实例统一封装：baseURL、超时、请求头注入 token、响应拦截解包 `Result`、错误码统一提示。
- 组件内不出现裸 URL，全部走 `api/<模块>`。
- GET 参数与 POST body 做类型约束；大 ID 用字符串避免精度丢失。
- 重复请求取消：同一个 key 的在途请求用 AbortController 取消。
- 401 跳登录、403 提示无权限、业务错误码走统一映射，不在组件里散落判断。

## 五、交互四态（强制）

每个数据展示位都要有：loading（骨架屏优先）、empty（引导操作的空态）、error（可重试）、success（正常内容）。
- 禁止 `alert` / `confirm` 做业务提示，用 ElMessage / ElMessageBox。
- 表单提交按钮加 `:loading`，提交中禁止重复点击。
- 删除、不可逆操作二次确认并说明后果。
- 键盘可达：按钮有 focus 态，弹窗支持 ESC 关闭。

## 六、权限控制

- 路由级：动态路由由后端返回权限标识生成，路由守卫校验；刷新后重建。
- 按钮级：封装 `v-permission` 指令或 `<Permission>` 组件，标识与后端一致（如 `task:create`）。
- 数据级：前端只做展示过滤，真正的隔离在后端 `tenant_id`，前端不可信任。

## 七、与原型对齐

`prototype/` 下的高保真 HTML 是交互基线：PC 14 页、小程序 13 页、平台后台 8 模块。
- 页面结构、字段、流程先对照原型再实现，差异要说明原因。
- 演示数据保持三端一致（团队 → 项目 → 阶段 → 任务 → 计划）。
- 小程序端若用 uni-app / 微信原生，复用同一套 API 与类型定义，文件名同样遵守英文语义化规范。

## 八、常见坑

- Element Plus 表格分页：分页组件与请求参数双向绑定容易死循环，用 watch + 显式查询触发。
- 表单校验：动态增删的完成条件列表用 `el-form-item` 的 `prop` 带索引，如 `conditions[0].content`。
- 日期时间格式与后端统一（`yyyy-MM-dd HH:mm:ss`）。
- 大列表虚拟滚动优先，不一次渲染上千行。

## 统计图表

- 统一 ECharts 5，按需引入 `echarts/core` 的图表与组件，不整包引入。
- 图表组件放 `components/charts/`，按用途命名，禁止 `Chart.vue`。
- 颜色取 CSS 变量，同一页面不超过 5 个色系；禁用 3D 与默认花哨动效。
- 超过 500 点开 `dataZoom` 或 `sampling: 'lttb'`；空数据渲染空态而非空画布。
- 用 `ResizeObserver` 自适应，`onUnmounted` 里 `dispose()`。

## 协作文档与导出

- 文档编辑器用 **Tiptap**（ProseMirror），协同接入 **Yjs**：`useDocCollab.ts` 负责 WS 连接、awareness、断线重发。
- 块组件按类型拆分（`blocks/HeadingBlock.vue`、`blocks/TableBlock.vue`），禁止一个组件里 if-else 铺十种块。
- 评论面板锚定 `blockId`，解决后折叠不删除；@ 复用通知通道。
- 阅读态与编辑态分开路由或分栏，只读成员不渲染编辑器工具栏。
- 导出中心四态齐全：排队（PENDING）、生成中（RUNNING）、可下载（SUCCESS）、已过期（EXPIRED）；下载用签名 URL，不使用 <a download> 直链。
- 大列表与搜索结果分页加载，禁止一次渲染上千条。
