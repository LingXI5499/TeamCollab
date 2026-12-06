<template>
  <div class="workbench">
    <!-- 抬头：角色、日期和本周事实，一眼定位今天的工作 -->
    <header class="head">
      <div class="head-text">
        <h1>工作台</h1>
        <p class="sub">
          {{ greeting }}，{{ userStore.displayName }}<span class="sep">·</span>{{ dateLine }}
        </p>
      </div>
      <div class="head-actions">
        <el-button v-if="perm.hasPerm('team:plan:view')" @click="router.push('/plans')">
          本周计划
        </el-button>
        <el-button v-if="perm.hasPerm('team:task:view')" type="primary" @click="router.push('/tasks')">
          任务看板
        </el-button>
      </div>
    </header>

    <el-alert
      v-if="error"
      :title="error"
      type="error"
      show-icon
      :closable="false"
      class="error"
    >
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <!-- 租户 BOSS 的全租户任务看板，普通成员不显示 -->
    <section v-if="isOwner" class="panel boss-board" v-loading="loading">
      <div class="panel-head compact">
        <div>
          <h2>全租户任务看板</h2>
          <p class="panel-sub">BOSS 视角 · 任务只由 BOSS 创建和分配</p>
        </div>
        <router-link class="meta link" to="/tasks">进入任务看板</router-link>
      </div>
      <div class="boss-figures">
        <div><span>任务总数</span><strong>{{ board?.total || 0 }}</strong></div>
        <div><span>待办</span><strong>{{ board?.todo || 0 }}</strong></div>
        <div><span>进行中</span><strong>{{ board?.doing || 0 }}</strong></div>
        <div><span>已完成</span><strong>{{ board?.done || 0 }}</strong></div>
        <div><span>逾期</span><strong class="danger">{{ board?.overdue || 0 }}</strong></div>
      </div>
      <p v-if="!board?.tasks?.length" class="empty-line">还没有任务，去任务看板创建第一条。</p>
      <el-table v-else :data="board.tasks.slice(0, 8)" size="small">
        <el-table-column prop="taskTitle" label="任务" min-width="220" show-overflow-tooltip />
        <el-table-column prop="projectName" label="项目" min-width="110" show-overflow-tooltip />
        <el-table-column prop="assigneeName" label="负责人" width="100" />
        <el-table-column label="状态" width="84">
          <template #default="{ row }">
            <span class="task-status" :class="displayStatus(row.status).toLowerCase()">{{ statusLabel(row.status) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="截止" width="104">
          <template #default="{ row }">
            <span :class="{ 'due-danger': isOverdue(row) }">{{ row.dueDate || '未设置' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <!-- 周进度：白底概览带，一个主动作数字，其余是辅助事实 -->
    <section class="week-band" v-loading="loading">
      <div class="week-main">
        <div class="week-heading">
          <h2>本周进度</h2>
          <span class="range">{{ weekStart }} — {{ weekEnd }}</span>
        </div>
        <div class="week-figure-row">
          <p class="week-figure">
            <strong>{{ completionRate }}</strong><span class="unit">%</span>
          </p>
          <p class="week-summary">
            <strong>{{ weekDone }} / {{ weekTotal }}</strong>
            <span>项任务完成</span>
          </p>
        </div>
        <div class="track" role="progressbar" :aria-valuenow="completionRate" aria-valuemin="0" aria-valuemax="100">
          <span :style="{ width: `${completionRate}%` }"></span>
        </div>
      </div>

      <div class="week-facts">
        <div class="fact">
          <span>我的任务</span>
          <strong>{{ myTasks.length }}</strong>
          <small>{{ myTasks.length ? '分配给我' : '暂时清空' }}</small>
        </div>
        <div class="fact">
          <span>逾期任务</span>
          <strong :class="{ danger: overdue.length }">{{ overdue.length }}</strong>
          <small>{{ overdue.length ? '超过计划完成日' : '节奏正常' }}</small>
        </div>
        <div class="fact">
          <span>未读通知</span>
          <strong>{{ unread }}</strong>
          <small><router-link to="/notices">通知中心</router-link></small>
        </div>
      </div>
    </section>

    <div class="columns">
      <div class="main-col">
      <section class="panel my-task-panel">
        <div class="panel-head compact">
          <div>
            <h2>我的任务</h2>
            <p class="panel-sub">我是负责人 · 按截止时间排序</p>
          </div>
          <router-link class="meta link" to="/tasks">全部任务</router-link>
        </div>
        <el-skeleton v-if="loading" :rows="3" animated />
        <p v-else-if="!myTasks.length" class="empty-line">暂时没有分配给我的任务。</p>
        <el-table v-else :data="myTasks.slice(0, 5)" size="small" class="my-task-table">
          <el-table-column label="任务" min-width="220">
            <template #default="{ row }">
              <div class="task-cell">
                <strong>{{ row.taskTitle }}</strong>
                <span>{{ row.taskNo }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="projectName" label="项目" min-width="94" show-overflow-tooltip />
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <span class="task-status" :class="displayStatus(row.status).toLowerCase()">{{ statusLabel(row.status) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="截止" width="96">
            <template #default="{ row }">
              <span :class="{ 'due-danger': isOverdue(row) }">{{ row.dueDate || '未设置' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="62" align="right">
            <template #default>
              <el-button link type="primary" @click="router.push('/tasks')">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <section class="panel plan-panel">
        <div class="panel-head">
          <div>
            <h2>本周计划</h2>
            <p class="panel-sub">按项目汇总本周投入与实际进度</p>
          </div>
          <span class="meta">{{ weekStart }} — {{ weekEnd }}</span>
        </div>

        <el-skeleton v-if="loading" :rows="4" animated />
        <el-empty v-else-if="!weekPlans.length" description="本周还没有创建周计划">
          <el-button v-if="perm.hasPerm('team:plan:manage')" @click="router.push('/plans')">
            去制定计划
          </el-button>
        </el-empty>

        <article v-for="plan in weekPlans" :key="plan.id" class="plan-item">
          <div class="plan-top">
            <div class="plan-title">
              <strong>{{ plan.projectName }}</strong>
              <el-tag size="small" :type="plan.status === 'PUBLISHED' ? 'success' : 'info'">
                {{ plan.status === 'PUBLISHED' ? '已发布' : '已提交' }}
              </el-tag>
            </div>
            <span class="hours fig">{{ plan.plannedHours }} / {{ plan.capacityHours }} h</span>
          </div>
          <p class="content">{{ plan.content || '未填写本周重点' }}</p>
          <ul class="tasks">
            <li v-for="item in plan.items" :key="item.id">
              <span class="task-title" :class="{ done: item.taskStatus === 'DONE' }">
                {{ item.taskTitle }}
              </span>
              <span class="task-status" :class="displayStatus(item.taskStatus).toLowerCase()">
                {{ statusLabel(item.taskStatus) }}
              </span>
              <span class="task-hours fig">{{ item.plannedHours }}h</span>
            </li>
          </ul>
        </article>
      </section>

      <section class="panel today-panel">
        <div class="panel-head compact">
          <div>
            <h2>今日安排</h2>
            <p class="panel-sub">按时间顺序 · 今日计划条目</p>
          </div>
          <span class="meta">{{ todayPlan?.items?.length || 0 }} 项</span>
        </div>
        <p v-if="!todayPlan" class="empty-line">今天还没有填写日计划。</p>
        <template v-else>
          <p v-if="todayPlan.content" class="today-content">{{ todayPlan.content }}</p>
          <ul v-if="todayPlan.items?.length" class="today-list">
            <li v-for="item in todayPlan.items" :key="item.id">
              <span class="today-dot" :class="displayStatus(item.taskStatus).toLowerCase()"></span>
              <div class="today-main">
                <strong>{{ item.taskTitle }}</strong>
                <span>{{ item.memberName || '我' }} · 计划 {{ item.plannedHours }}h</span>
              </div>
              <span class="task-status" :class="displayStatus(item.taskStatus).toLowerCase()">{{ statusLabel(item.taskStatus) }}</span>
            </li>
          </ul>
          <p v-else class="empty-line">今天还没有安排具体任务。</p>
        </template>
      </section>

      <section v-if="perm.hasPerm('team:project:view')" class="panel projects-panel">
        <div class="panel-head compact">
          <div>
            <h2>项目进度</h2>
            <p class="panel-sub">按任务完成数排序，最多显示 5 个</p>
          </div>
          <router-link class="meta link" to="/projects">全部项目</router-link>
        </div>
        <p v-if="!topProjects.length" class="empty-line">暂无可见项目。</p>
        <ul v-else class="project-rows">
          <li v-for="project in topProjects" :key="project.id">
            <div class="project-main">
              <strong>{{ project.projectName }}</strong>
              <span>{{ project.projectCode }} · {{ project.ownerName || '未分配负责人' }}</span>
            </div>
            <div class="project-progress">
              <el-progress
                :percentage="projectProgress(project)"
                :stroke-width="4"
                :show-text="false"
                :color="projectProgress(project) >= 80 ? 'var(--tc-success)' : 'var(--tc-primary)'"
              />
              <span class="fig">{{ project.doneTaskCount || 0 }} / {{ project.taskCount || 0 }}</span>
            </div>
            <span class="project-status">{{ projectStatus(project.status) }}</span>
          </li>
        </ul>
      </section>
      </div>

      <aside class="side">
        <section class="panel">
          <div class="panel-head compact">
            <h2>我的任务</h2>
            <span class="meta">{{ myTasks.length }} 项</span>
          </div>
          <p v-if="!myTasks.length" class="empty-line">暂时没有分配给我的任务。</p>
          <ul class="plain-list">
            <li v-for="task in myTasks.slice(0, 4)" :key="task.id">
              <div class="plain-main">
                <strong>{{ task.taskTitle }}</strong>
                <span class="meta-line">{{ task.projectName }} · {{ statusLabel(task.status) }}</span>
              </div>
              <span class="due fig">{{ task.dueDate?.slice(5) || '—' }}</span>
            </li>
          </ul>
          <router-link v-if="myTasks.length" class="more" to="/tasks">查看全部任务</router-link>
        </section>

        <section class="panel">
          <div class="panel-head compact">
            <h2>逾期提醒</h2>
            <span class="meta">{{ overdue.length }} 项</span>
          </div>
          <p v-if="!overdue.length" class="empty-line">没有逾期任务，节奏正常。</p>
          <ul class="plain-list">
            <li v-for="task in overdue.slice(0, 4)" :key="task.id">
              <div class="plain-main">
                <strong>{{ task.taskTitle }}</strong>
                <span class="meta-line">{{ task.projectName }} · 截止 {{ task.dueDate }}</span>
              </div>
              <span class="overdue-mark">逾期</span>
            </li>
          </ul>
        </section>

        <section class="panel quick">
          <div class="panel-head compact">
            <h2>常用入口</h2>
          </div>
          <div class="quick-grid">
            <router-link v-for="link in quickLinks" :key="link.path" :to="link.path">
              {{ link.name }}
            </router-link>
          </div>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { projectApi, reportApi, taskApi, type TaskBoardData, type TaskData, type WeekPlanData, type WorkbenchData } from '@/api'
import { noticeApi } from '@/api/notice'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 工作台：登录后的第一屏。
 *
 * 三个请求并行：工作台聚合、未读数、项目进度。
 * 计划、待验收、逾期都在聚合里，避免首屏串行请求。
 */
const router = useRouter()
const userStore = useUserStore()
const perm = usePermissionStore()

const loading = ref(true)
const error = ref('')
const data = ref<WorkbenchData | null>(null)
const unread = ref(0)
const projects = ref<ProjectSummary[]>([])
const myTasks = ref<TaskData[]>([])
const board = ref<TaskBoardData | null>(null)
const isOwner = computed(() => ['OWNER', 'TENANT_OWNER'].includes(userStore.teamRole))

interface ProjectSummary {
  id: string
  projectCode: string
  projectName: string
  ownerName?: string
  status: string
  taskCount?: number
  doneTaskCount?: number
}

const topProjects = computed(() =>
  [...projects.value]
    .sort((a, b) => {
      const activeDiff = Number(b.status === 'ACTIVE') - Number(a.status === 'ACTIVE')
      return activeDiff || (b.taskCount || 0) - (a.taskCount || 0)
    })
    .slice(0, 5)
)

const PROJECT_STATUS: Record<string, string> = {
  ACTIVE: '进行中',
  COMPLETED: '已完成',
  ARCHIVED: '已归档',
  PAUSED: '已暂停'
}

function projectStatus(status: string) {
  return PROJECT_STATUS[status] || status
}

function projectProgress(project: ProjectSummary) {
  const total = project.taskCount || 0
  if (!total) return 0
  return Math.round(((project.doneTaskCount || 0) / total) * 100)
}

const weekPlans = computed<WeekPlanData[]>(() => data.value?.weekPlans || [])
const todayPlan = computed(() => data.value?.todayPlan || null)
const pending = computed<TaskData[]>(() => data.value?.pendingVerifications || [])
const overdue = computed<TaskData[]>(() => data.value?.overdueTasks || [])
const weekTotal = computed(() => data.value?.weekTaskTotal || 0)
const weekDone = computed(() => data.value?.weekTaskDone || 0)
const completionRate = computed(() =>
  weekTotal.value === 0 ? 0 : Math.round((weekDone.value / weekTotal.value) * 100)
)
const weekStart = computed(() => data.value?.weekStart || '')
const weekEnd = computed(() => {
  if (!data.value?.weekStart) return ''
  // 用本地日期加 6 天，不能走 toISOString（会被时区偏移拉回前一天）
  const [year, month, day] = data.value.weekStart.split('-').map(Number)
  const end = new Date(year, month - 1, day + 6)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${end.getFullYear()}-${pad(end.getMonth() + 1)}-${pad(end.getDate())}`
})

const dateLine = computed(() => {
  const now = new Date()
  const weekdays = ['日', '一', '二', '三', '四', '五', '六']
  return `${now.getFullYear()} 年 ${now.getMonth() + 1} 月 ${now.getDate()} 日 · 星期${weekdays[now.getDay()]}`
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '深夜好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const quickLinks = computed(() =>
  [
    { name: '项目', path: '/projects', perm: 'team:project:view' },
    { name: '任务看板', path: '/tasks', perm: 'team:task:view' },
    { name: '计划', path: '/plans', perm: 'team:plan:view' },
    { name: '团队群聊', path: '/chat', perm: 'team:project:view' },
    { name: '客服工单', path: '/support', perm: 'team:support:ticket:view' },
    { name: '团队成员', path: '/team/members', perm: 'team:member:view' }
  ].filter((link) => perm.hasPerm(link.perm))
)

const DISPLAY_STATUS: Record<string, string> = {
  SUBMITTED: 'DOING',
  BLOCKED: 'DOING',
  REOPENED: 'TODO',
  REJECTED: 'TODO'
}

// 历史状态统一映射为 MVP 三态展示
function displayStatus(status: string) {
  return DISPLAY_STATUS[status] || status
}

const STATUS_LABEL: Record<string, string> = {
  TODO: '待开始',
  DOING: '进行中',
  BLOCKED: '受阻',
  SUBMITTED: '待验收',
  DONE: '已完成',
  REJECTED: '已驳回',
  REOPENED: '重新打开'
}

function statusLabel(status: string) {
  return STATUS_LABEL[displayStatus(status)] || status
}

function isOverdue(task: TaskData) {
  if (!task.dueDate || task.status === 'DONE') return false
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
  return task.dueDate < today
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [workbench, unreadResult, projectResult, mineResult, boardResult] = await Promise.all([
      reportApi.workbench(),
      noticeApi.unreadCount().catch(() => ({ unread: 0 })),
      // 项目进度是增强信息，权限不足时留空，不影响工作台主体
      projectApi.list().catch(() => []),
      // 我的任务是增强信息，权限不足时留空
      taskApi.mine({ limit: 50 }).catch(() => []),
      taskApi.board().catch(() => null)
    ])
    data.value = workbench
    unread.value = unreadResult?.unread || 0
    projects.value = (projectResult as ProjectSummary[]) || []
    board.value = boardResult
    myTasks.value = ((mineResult as TaskData[]) || [])
      .slice()
      .sort((a, b) => (a.dueDate || '9999').localeCompare(b.dueDate || '9999'))
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '工作台加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.workbench {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.boss-board {
  border: 1px solid #eaecf0;
  border-radius: var(--tc-radius);
  background: #fff;
}

.boss-figures {
  display: flex;
  flex-wrap: wrap;
  gap: 28px;
  margin: 4px 0 14px;
}

.boss-figures div {
  display: flex;
  align-items: baseline;
  gap: 7px;
}

.boss-figures span {
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.boss-figures strong {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 22px;
  font-weight: 550;
}

.boss-figures .danger {
  color: var(--tc-danger);
}

/* ---------- 抬头 ---------- */
.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  min-width: 0;
  padding-top: 2px;
}

.head-text {
  min-width: 0;
}

.head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.2;
}

.sub {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}

.sub .sep {
  color: var(--tc-border-strong);
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

.error {
  margin: 0;
}

/* ---------- 周进度：白色概览带 ---------- */
.week-band {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  overflow: hidden;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}

.week-main {
  padding: 18px 22px;
  min-width: 0;
}

.week-heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
}

.week-heading h2 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}

.week-heading .range {
  color: var(--tc-text-muted);
  font-size: 11px;
  white-space: nowrap;
}

.week-figure-row {
  display: flex;
  align-items: flex-end;
  gap: 18px;
  margin: 6px 0 12px;
}

.week-figure {
  display: flex;
  align-items: baseline;
  gap: 2px;
  margin: 0;
  line-height: 1;
}

.week-figure strong {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 38px;
  font-weight: 500;
  letter-spacing: -0.04em;
  font-variant-numeric: tabular-nums;
}

.week-figure .unit {
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 13px;
}

.week-summary {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin: 0 0 5px;
  color: var(--tc-text-muted);
  font-size: 11px;
}

.week-summary strong {
  color: var(--tc-text-secondary);
  font-family: var(--tc-font-figure);
  font-size: 12px;
  font-weight: 500;
}

.track {
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--tc-surface-3);
}

.track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--tc-primary);
  transition: width 400ms cubic-bezier(0.22, 1, 0.36, 1);
}

.week-facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  border-left: 1px solid var(--tc-border);
  background: var(--tc-surface-2);
}

.fact {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 18px 16px;
  border-left: 1px solid var(--tc-border);
}

.fact:first-child {
  border-left: 0;
}

.fact > span {
  color: var(--tc-text-muted);
  font-size: 11px;
}

.fact strong {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 22px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
  line-height: 1.25;
}

.fact strong.danger {
  color: var(--tc-danger);
}

.fact small {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.fact small a {
  color: var(--tc-text-secondary);
  text-decoration: none;
}

.fact small a:hover {
  color: var(--tc-primary);
  text-decoration: underline;
}

/* ---------- 两栏 ---------- */
.columns {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(292px, 1fr);
  gap: 20px;
  align-items: start;
}

.panel {
  padding: 20px 22px;
}

.side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.main-col {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0;
}

/* ---------- 我的任务 / 今日安排 ---------- */
.my-task-table :deep(.el-table__cell) {
  padding: 8px 0;
}

.task-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.task-cell strong {
  overflow: hidden;
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-cell span {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.due-danger {
  color: var(--tc-danger);
  font-weight: 500;
}

.today-content {
  margin: 0 0 10px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}

.today-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.today-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-top: 1px solid var(--tc-surface-2);
}

.today-list li:first-child {
  border-top: 0;
}

.today-dot {
  width: 7px;
  height: 7px;
  flex: none;
  border-radius: 50%;
  background: var(--tc-text-muted);
}

.today-dot.doing,
.today-dot.submitted {
  background: var(--tc-primary);
}

.today-dot.done {
  background: var(--tc-success);
}

.today-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.today-main strong {
  overflow: hidden;
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.today-main span {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

/* ---------- 项目进度 ---------- */
.project-rows {
  margin: 0;
  padding: 0;
  list-style: none;
}

.project-rows li {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(140px, 0.9fr) 58px;
  gap: 18px;
  align-items: center;
  padding: 11px 0;
  border-top: 1px solid var(--tc-surface-2);
}

.project-rows li:first-child {
  border-top: 0;
  padding-top: 2px;
}

.project-main {
  min-width: 0;
}

.project-main strong {
  display: block;
  overflow: hidden;
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.project-main span {
  display: block;
  margin-top: 2px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.project-progress {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.project-progress :deep(.el-progress) {
  flex: 1;
  min-width: 0;
}

.project-progress > span {
  flex: none;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.project-status {
  color: var(--tc-text-muted);
  font-size: 10.5px;
  text-align: right;
}

.link {
  color: var(--tc-text-secondary);
  text-decoration: none;
}

.link:hover {
  color: var(--tc-primary);
  text-decoration: underline;
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.panel-head.compact {
  align-items: baseline;
  margin-bottom: 10px;
}

.panel-head h2 {
  margin: 0;
  color: var(--tc-text);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.panel-sub {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.meta {
  flex: none;
  color: var(--tc-text-muted);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.plan-item + .plan-item {
  margin-top: 18px;
  padding-top: 18px;
  border-top: 1px solid var(--tc-border);
}

.plan-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.plan-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.plan-title strong {
  color: var(--tc-text);
  font-size: 14px;
  font-weight: 600;
}

.hours {
  flex: none;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
}

.content {
  margin: 7px 0 10px;
  color: var(--tc-text-secondary);
  font-size: 12.5px;
  line-height: 1.65;
}

.tasks {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--tc-border);
}

.tasks li {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px solid var(--tc-surface-2);
  font-size: 12.5px;
}

.task-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: var(--tc-text);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-title.done {
  color: var(--tc-text-muted);
  text-decoration: line-through;
}

.task-status {
  flex: none;
  color: var(--tc-text-muted);
  font-size: 11px;
}

.task-status.doing,
.task-status.submitted {
  color: var(--tc-warning);
}

.task-status.done {
  color: var(--tc-success);
}

.task-hours {
  flex: none;
  width: 42px;
  color: var(--tc-text-muted);
  font-size: 11px;
  text-align: right;
}

/* ---------- 右栏列表 ---------- */
.plain-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.plain-list li {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-top: 1px solid var(--tc-surface-2);
}

.plain-list li:first-child {
  border-top: 0;
  padding-top: 2px;
}

.plain-main {
  min-width: 0;
}

.plain-list strong {
  display: block;
  overflow: hidden;
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 500;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.meta-line {
  display: block;
  margin-top: 3px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.due {
  flex: none;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.overdue-mark {
  flex: none;
  color: var(--tc-danger);
  font-size: 10.5px;
  font-weight: 500;
}

.empty-line {
  margin: 0;
  padding: 2px 0 4px;
  color: var(--tc-text-muted);
  font-size: 12px;
}

.more {
  display: inline-block;
  margin-top: 10px;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
  text-decoration: none;
}

.more:hover {
  color: var(--tc-primary);
  text-decoration: underline;
}

.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}

.quick-grid a {
  padding: 9px 10px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius-sm);
  color: var(--tc-text-secondary);
  font-size: 12px;
  text-decoration: none;
  transition: border-color 150ms ease, color 150ms ease, background-color 150ms ease;
}

.quick-grid a:hover {
  border-color: var(--tc-border-strong);
  background: var(--tc-surface-2);
  color: var(--tc-text);
}

@media (max-width: 1100px) {
  .week-band {
    grid-template-columns: 1fr;
  }
  .week-facts {
    border-top: 1px solid var(--tc-border);
    border-left: 0;
  }
  .fact {
    padding: 14px 18px;
  }
  .columns {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .head {
    flex-direction: column;
    align-items: flex-start;
    gap: 14px;
  }
  .head h1 {
    font-size: 22px;
  }
  .week-main {
    padding: 16px 18px;
  }
  .week-figure strong {
    font-size: 34px;
  }
  .week-facts {
    grid-template-columns: 1fr;
  }
  .fact {
    flex-direction: row;
    align-items: baseline;
    justify-content: space-between;
    gap: 8px;
    border-top: 1px solid var(--tc-border);
  }
  .fact:first-child {
    border-top: 0;
  }
  .fact strong {
    font-size: 20px;
  }
  .fact small {
    display: none;
  }
  .panel {
    padding: 16px;
  }
  .project-rows li {
    grid-template-columns: 1fr;
    gap: 6px;
  }
  .project-status {
    text-align: left;
  }
}
</style>
