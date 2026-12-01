<template>
  <div class="workbench">
    <!-- 抬头：一眼看到"今天是谁、这周到哪一步" -->
    <header class="head">
      <div>
        <p class="date-line">{{ dateLine }}</p>
        <h1>{{ greeting }}，{{ userStore.displayName }}</h1>
        <p class="sub">
          本周 {{ weekTotal }} 项任务已推进 {{ weekDone }} 项
          <template v-if="pending.length">，{{ pending.length }} 项等待你验收</template>
          <template v-if="overdue.length">，{{ overdue.length }} 项已逾期</template>
        </p>
      </div>
      <div class="head-actions">
        <el-button v-if="perm.hasPerm('team:plan:view')" text @click="router.push('/plans')">
          本周计划 →
        </el-button>
        <el-button v-if="perm.hasPerm('team:task:view')" type="primary" @click="router.push('/tasks')">
          我的任务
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

    <!-- 指标条：数字优先，不做三张等宽卡片 -->
    <section class="stats" v-loading="loading">
      <div class="stat main-stat">
        <span class="label">本周完成率</span>
        <strong class="value">{{ completionRate }}<small>%</small></strong>
        <el-progress
          :percentage="completionRate"
          :show-text="false"
          :stroke-width="4"
          color="var(--tc-primary)"
        />
        <span class="hint">{{ weekDone }} / {{ weekTotal }} 项</span>
      </div>
      <div class="stat">
        <span class="label">待我验收</span>
        <strong class="value">{{ pending.length }}</strong>
        <span class="hint">{{ pending.length ? '对方已提交，等确认' : '已清空' }}</span>
      </div>
      <div class="stat">
        <span class="label">逾期任务</span>
        <strong class="value" :class="{ danger: overdue.length }">{{ overdue.length }}</strong>
        <span class="hint">{{ overdue.length ? '已超过计划完成日' : '没有逾期' }}</span>
      </div>
      <div class="stat">
        <span class="label">未读通知</span>
        <strong class="value">{{ unread }}</strong>
        <span class="hint">
          <router-link to="/notices">去通知中心</router-link>
        </span>
      </div>
    </section>

    <div class="columns">
      <section class="panel plan-panel">
        <div class="panel-head">
          <h2>本周计划</h2>
          <span class="meta">{{ weekStart }} — {{ weekEnd }}</span>
        </div>

        <el-skeleton v-if="loading" :rows="4" animated />
        <el-empty v-else-if="!weekPlans.length" description="本周还没有创建周计划">
          <el-button v-if="perm.hasPerm('team:plan:manage')" @click="router.push('/plans')">
            去制定计划
          </el-button>
        </el-empty>

        <div v-for="plan in weekPlans" :key="plan.id" class="plan-item">
          <div class="plan-top">
            <div>
              <strong>{{ plan.projectName }}</strong>
              <el-tag size="small" :type="plan.status === 'PUBLISHED' ? 'success' : 'info'">
                {{ plan.status === 'PUBLISHED' ? '已发布' : '已提交' }}
              </el-tag>
            </div>
            <span class="hours">{{ plan.plannedHours }} / {{ plan.capacityHours }} h</span>
          </div>
          <p class="content">{{ plan.content || '未填写本周重点' }}</p>
          <ul class="tasks">
            <li v-for="item in plan.items" :key="item.id">
              <span class="task-title" :class="{ done: item.taskStatus === 'DONE' }">
                {{ item.taskTitle }}
              </span>
              <span class="task-meta">
                {{ statusLabel(item.taskStatus) }} · {{ item.plannedHours }}h
              </span>
            </li>
          </ul>
        </div>
      </section>

      <aside class="side">
        <section class="panel">
          <div class="panel-head">
            <h2>待我验收</h2>
            <span class="meta">{{ pending.length }} 项</span>
          </div>
          <p v-if="!pending.length" class="empty-line">暂时没有待验收任务。</p>
          <ul class="plain-list">
            <li v-for="task in pending.slice(0, 4)" :key="task.id">
              <span class="dot warning"></span>
              <div>
                <strong>{{ task.taskTitle }}</strong>
                <span class="meta-line">{{ task.projectName }} · {{ task.assigneeName }} 提交</span>
              </div>
              <span class="due">{{ task.dueDate?.slice(5) }}</span>
            </li>
          </ul>
        </section>

        <section class="panel">
          <div class="panel-head">
            <h2>逾期提醒</h2>
            <span class="meta">{{ overdue.length }} 项</span>
          </div>
          <p v-if="!overdue.length" class="empty-line">没有逾期任务，节奏正常。</p>
          <ul class="plain-list">
            <li v-for="task in overdue.slice(0, 4)" :key="task.id">
              <span class="dot danger"></span>
              <div>
                <strong>{{ task.taskTitle }}</strong>
                <span class="meta-line">{{ task.projectName }} · 截止 {{ task.dueDate }}</span>
              </div>
            </li>
          </ul>
        </section>

        <section class="panel quick">
          <div class="panel-head">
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
import { reportApi, type TaskData, type WeekPlanData, type WorkbenchData } from '@/api'
import { noticeApi } from '@/api/notice'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 工作台：登录后的第一屏。
 *
 * 只打两个接口：工作台聚合（1 次）+ 未读数（1 次）。
 * 计划、待验收、逾期都在聚合里，避免首屏串行请求。
 */
const router = useRouter()
const userStore = useUserStore()
const perm = usePermissionStore()

const loading = ref(true)
const error = ref('')
const data = ref<WorkbenchData | null>(null)
const unread = ref(0)

const weekPlans = computed<WeekPlanData[]>(() => data.value?.weekPlans || [])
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
    { name: '账单与套餐', path: '/billing', perm: 'team:billing:view' },
    { name: '团队审计', path: '/audit', perm: 'team:audit:view' },
    { name: '客服工单', path: '/support', perm: 'team:support:ticket:view' },
    { name: '成员与席位', path: '/team/members', perm: 'team:member:view' },
    { name: '导出中心', path: '/exports', perm: 'team:audit:view' }
  ].filter((link) => perm.hasPerm(link.perm))
)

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
  return STATUS_LABEL[status] || status
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [workbench, unreadResult] = await Promise.all([
      reportApi.workbench(),
      noticeApi.unreadCount().catch(() => ({ unread: 0 }))
    ])
    data.value = workbench
    unread.value = unreadResult?.unread || 0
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
  gap: 18px;
}
.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  padding: 4px 2px 0;
}
.date-line {
  margin: 0 0 8px;
  color: var(--tc-text-muted);
  font-size: 11px;
  letter-spacing: 0.08em;
}
.head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 25px;
  font-weight: 600;
  letter-spacing: -0.03em;
}
.sub {
  margin: 8px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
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
.stats {
  display: grid;
  grid-template-columns: 1.6fr repeat(3, 1fr);
  gap: 1px;
  overflow: hidden;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-border);
}
.stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  background: var(--tc-surface);
}
.label {
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.value {
  color: var(--tc-text);
  font-size: 28px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
  line-height: 1.1;
}
.value small {
  margin-left: 2px;
  font-size: 13px;
  font-weight: 500;
}
.value.danger {
  color: var(--tc-danger);
}
.hint {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.hint a {
  color: var(--tc-primary);
  text-decoration: none;
}
.columns {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(280px, 1fr);
  gap: 16px;
  align-items: start;
}
.panel {
  padding: 18px 20px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}
.panel-head h2 {
  margin: 0;
  color: var(--tc-text);
  font-size: 15px;
  font-weight: 600;
}
.meta {
  color: var(--tc-text-muted);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}
.plan-item + .plan-item {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px dashed var(--tc-border);
}
.plan-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.plan-top strong {
  margin-right: 8px;
  color: var(--tc-text);
  font-size: 14px;
}
.hours {
  color: var(--tc-text-secondary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}
.content {
  margin: 7px 0 10px;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}
.tasks {
  margin: 0;
  padding: 0;
  list-style: none;
}
.tasks li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 0;
  border-top: 1px solid #f1f5f9;
  font-size: 13px;
}
.task-title.done {
  color: var(--tc-text-muted);
  text-decoration: line-through;
}
.task-meta {
  flex: none;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.empty-line {
  margin: 0;
  padding: 6px 0;
  color: var(--tc-text-muted);
  font-size: 12px;
}
.plain-list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.plain-list li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 9px 0;
  border-top: 1px solid #f1f5f9;
}
.plain-list li:first-child {
  border-top: none;
}
.plain-list strong {
  display: block;
  color: var(--tc-text);
  font-size: 13px;
  font-weight: 500;
  line-height: 1.45;
}
.meta-line {
  display: block;
  margin-top: 3px;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.dot {
  width: 6px;
  height: 6px;
  flex: none;
  margin-top: 6px;
  border-radius: 50%;
}
.dot.warning {
  background: var(--tc-warning);
}
.dot.danger {
  background: var(--tc-danger);
}
.due {
  flex: none;
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}
.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.quick-grid a {
  padding: 9px 10px;
  border: 1px solid var(--tc-border);
  border-radius: 6px;
  color: var(--tc-text-secondary);
  font-size: 12px;
  text-decoration: none;
  transition: border-color 0.2s, color 0.2s;
}
.quick-grid a:hover {
  border-color: var(--tc-primary);
  color: var(--tc-primary);
}
@media (max-width: 1100px) {
  .stats {
    grid-template-columns: 1fr 1fr;
  }
  .columns {
    grid-template-columns: 1fr;
  }
}
</style>
