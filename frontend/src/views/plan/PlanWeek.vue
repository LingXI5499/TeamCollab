<template>
  <div class="plan-week">
    <header class="head">
      <div>
        <p class="eyebrow">PLAN / WEEK</p>
        <h1>周 / 日计划</h1>
        <p class="sub">
          上方是一周日期，默认选中今天；下方只看选中日期当天的任务。周计划按项目汇总，日计划按截止日期落到每一天。
        </p>
      </div>
      <div class="head-stats">
        <div class="head-stat">
          <strong>{{ weekTasks.length }}</strong>
          <span>本周我的任务</span>
        </div>
        <div class="head-stat">
          <strong>{{ weekDoneRate }}%</strong>
          <span>本周完成率</span>
        </div>
        <div class="head-stat">
          <strong>{{ capacityText || '—' }}</strong>
          <span>周计划投入</span>
        </div>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <section v-loading="loading" class="week-board">
      <div class="week-board-head">
        <div>
          <p class="eyebrow">WEEK BOARD</p>
          <h2>{{ rangeLabel }}</h2>
        </div>
        <div class="week-board-meta">
          <span class="badge">本周</span>
          <span>{{ weekTasks.length }} 个任务</span>
          <span class="dot-sep">·</span>
          <span>完成 {{ weekDoneCount }} 个</span>
        </div>
      </div>

      <div class="week-days">
        <button
          v-for="day in weekDays"
          :key="day.date"
          type="button"
          class="day-card"
          :class="{ active: day.date === selectedDate, today: day.isToday }"
          @click="selectedDate = day.date"
        >
          <div class="day-top">
            <span>{{ day.weekday }}</span>
            <span v-if="day.isToday" class="today-tag">今天</span>
          </div>
          <strong>{{ day.day }}</strong>
          <span class="day-month">{{ day.month }} 月</span>
          <div class="day-count">
            <span>{{ day.count }} 项</span>
            <span>{{ day.hours }}h</span>
          </div>
          <div class="day-bar">
            <i :style="{ width: day.percent + '%' }"></i>
          </div>
        </button>
      </div>
    </section>

    <div class="columns">
      <section v-loading="loading" class="panel day-panel">
        <div class="panel-head">
          <div>
            <h2>日计划</h2>
            <p class="panel-sub">{{ selectedDayLabel }} · {{ dayTasks.length }} 个任务 · {{ dayHours }}h</p>
          </div>
          <router-link class="link" to="/tasks">打开任务看板</router-link>
        </div>

        <div v-if="dayTasks.length" class="task-list">
          <article
            v-for="task in dayTasks"
            :key="task.id"
            class="task-card"
            @click="openDetail(task)"
          >
            <div class="task-card-top">
              <span class="status-dot" :class="task.status.toLowerCase()"></span>
              <span class="task-no">{{ task.taskNo }}</span>
              <el-tag size="small" :type="priorityMeta(task.priority).type" effect="plain">
                {{ priorityMeta(task.priority).label }}
              </el-tag>
              <span class="task-status" :class="task.status.toLowerCase()">{{ statusLabel(task.status) }}</span>
            </div>
            <h3>{{ task.taskTitle }}</h3>
            <p class="task-meta">
              {{ task.projectName }}
              <template v-if="task.phaseName"> · {{ task.phaseName }}</template>
            </p>
            <div class="task-foot">
              <span>{{ task.assigneeName || '未指派' }}</span>
              <span>{{ Number(task.estimateHours || 0) }}h</span>
              <span :class="{ 'due-danger': isOverdue(task) }">
                {{ isOverdue(task) ? '已逾期' : '截止' }} {{ task.dueDate }}
              </span>
              <el-button link type="primary" @click.stop="openDetail(task)">查看详情</el-button>
            </div>
          </article>
        </div>

        <el-empty v-else-if="!loading" :description="`${selectedDayLabel}没有到期的任务`">
          <div class="empty-extra">
            <p v-if="otherDaysWithTasks.length">本周还有 {{ otherDaysWithTasks.length }} 天有任务，可以直接跳过去：</p>
            <div class="empty-days">
              <button
                v-for="day in otherDaysWithTasks"
                :key="day.date"
                type="button"
                class="empty-day"
                @click="selectedDate = day.date"
              >
                {{ day.weekday }} {{ day.month }}/{{ day.day }} · {{ day.count }} 项
              </button>
            </div>
            <el-button type="primary" plain @click="router.push('/tasks')">去任务看板看看</el-button>
          </div>
        </el-empty>
      </section>

      <aside class="side">
        <section class="panel">
          <div class="panel-head">
            <div>
              <h2>本周计划</h2>
              <p class="panel-sub">按项目汇总 · {{ plans.length }} 份</p>
            </div>
            <router-link class="link" to="/plans">计划总览</router-link>
          </div>

          <el-empty v-if="!plans.length" description="本周还没有周计划" :image-size="70" />

          <article v-for="plan in plans" :key="plan.id" class="week-plan">
            <div class="week-plan-head">
              <strong>{{ plan.projectName }}</strong>
              <el-tag size="small" :type="plan.status === 'PUBLISHED' ? 'success' : 'info'">
                {{ plan.status === 'PUBLISHED' ? '已发布' : '已提交' }}
              </el-tag>
            </div>
            <p class="week-plan-content">{{ plan.content || '未填写本周重点' }}</p>
            <div class="week-plan-hours">
              <span>计划工时</span>
              <div class="bar"><i :style="{ width: loadWidth(plan) }"></i></div>
              <span class="mono">{{ plan.plannedHours }} / {{ plan.capacityHours }} h</span>
            </div>
            <ul class="week-plan-items">
              <li v-for="item in plan.items?.slice(0, 3)" :key="item.id">
                <span class="status-dot" :class="item.taskStatus.toLowerCase()"></span>
                <span class="title">{{ item.taskTitle }}</span>
                <span class="item-meta">{{ item.plannedHours }}h</span>
              </li>
              <li v-if="!plan.items?.length" class="no-item">还没有任务排入本周</li>
            </ul>
          </article>
        </section>

        <section class="panel note">
          <h2>计划口径</h2>
          <ul>
            <li>周计划按「周一起算」，跨项目各一份。</li>
            <li>日计划按任务截止日期落到每一天，选中日期即可查看。</li>
            <li>计划工时 vs 本周可投入工时，按项目分别计算。</li>
          </ul>
        </section>
      </aside>
    </div>

    <el-drawer v-model="detailVisible" title="任务详情" size="500px" destroy-on-close>
      <div v-loading="detailLoading" class="task-detail">
        <template v-if="detail">
          <div class="detail-head">
            <span class="task-no">{{ detail.taskNo }}</span>
            <el-tag size="small" :type="priorityMeta(detail.priority).type" effect="plain">
              {{ priorityMeta(detail.priority).label }}
            </el-tag>
            <el-tag size="small" :type="statusMeta(detail.status).type">
              {{ statusLabel(detail.status) }}
            </el-tag>
          </div>
          <h2>{{ detail.taskTitle }}</h2>
          <p class="detail-project">{{ detail.projectName }}<template v-if="detail.phaseName"> · {{ detail.phaseName }}</template></p>

          <el-descriptions :column="1" border size="small" class="detail-desc">
            <el-descriptions-item label="负责人">{{ detail.assigneeName || '未指派' }}</el-descriptions-item>
            <el-descriptions-item label="验收人">{{ detail.verifierName || '未设置' }}</el-descriptions-item>
            <el-descriptions-item label="截止日期">
              <span :class="{ 'due-danger': isOverdue(detail) }">{{ detail.dueDate || '未设置' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="预估工时">{{ Number(detail.estimateHours || 0) }}h</el-descriptions-item>
            <el-descriptions-item v-if="detail.taskDesc" label="任务说明">
              <span class="pre-line">{{ detail.taskDesc }}</span>
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.rejectReason" label="退回原因">
              <span class="due-danger">{{ detail.rejectReason }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <div v-if="detail.conditions?.length" class="conditions">
            <h3>完成条件</h3>
            <ul>
              <li v-for="item in detail.conditions" :key="item.id">
                <span class="check" :class="{ checked: item.checked }">{{ item.checked ? '✓' : '' }}</span>
                <span>{{ item.content }}</span>
                <em v-if="item.required">必选</em>
              </li>
            </ul>
          </div>

          <div class="drawer-actions">
            <el-button @click="detailVisible = false">关闭</el-button>
            <el-button type="primary" @click="goTaskBoard">去任务看板</el-button>
          </div>
        </template>
        <el-empty v-else-if="!detailLoading" description="任务详情加载失败" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { reportApi, taskApi, type TaskData, type WeekPlanData } from '@/api'
import { HttpError } from '@/api/http'

/**
 * 周 / 日计划：
 * 上方是一周日期看板，默认落在今天；下方只展示选中日期当天到期的任务。
 * 周计划汇总继续复用工作台接口，避免被项目上下文权限卡住。
 * 任务详情走 /api/tasks/{id}，只读展示，不在本页做状态流转。
 */
interface DayCell {
  date: string
  day: string
  month: string
  weekday: string
  isToday: boolean
  count: number
  hours: number
  percent: number
}

interface TaskCondition {
  id: string
  content: string
  required?: number
  checked?: number
}

interface TaskDetailData extends TaskData {
  taskDesc?: string
  rejectReason?: string
  conditions?: TaskCondition[]
}

const router = useRouter()
const loading = ref(true)
const error = ref('')
const plans = ref<WeekPlanData[]>([])
const myTasks = ref<TaskData[]>([])
const weekStart = ref('')
const today = ref('')
const selectedDate = ref('')

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<TaskDetailData | null>(null)

const PRIORITY_META: Record<string, { label: string; type: 'info' | 'warning' | 'danger' }> = {
  URGENT: { label: '紧急', type: 'danger' },
  HIGH: { label: '高', type: 'warning' },
  NORMAL: { label: '普通', type: 'info' },
  LOW: { label: '低', type: 'info' }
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

const STATUS_TYPE: Record<string, 'info' | 'primary' | 'warning' | 'success' | 'danger'> = {
  TODO: 'info',
  DOING: 'primary',
  BLOCKED: 'danger',
  SUBMITTED: 'warning',
  DONE: 'success',
  REJECTED: 'danger',
  REOPENED: 'warning'
}

function priorityMeta(priority: string) {
  return PRIORITY_META[priority] || PRIORITY_META.NORMAL
}

function statusMeta(status: string) {
  return { type: STATUS_TYPE[status] || 'info' }
}

function statusLabel(status: string) {
  return STATUS_LABEL[status] || status
}

function pad(n: number) {
  return String(n).padStart(2, '0')
}

function dateString(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function todayLocal() {
  return dateString(new Date())
}

function parseDate(value: string) {
  const [year, month, day] = value.split('-').map(Number)
  return new Date(year, month - 1, day)
}

function mondayOf(value: string) {
  const date = parseDate(value)
  const day = date.getDay()
  date.setDate(date.getDate() + (day === 0 ? -6 : 1 - day))
  return date
}

const weekStartDate = computed(() => mondayOf(weekStart.value || today.value || todayLocal()))

const weekDays = computed<DayCell[]>(() => {
  const start = weekStartDate.value
  return Array.from({ length: 7 }, (_, index) => {
    const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + index)
    const dateText = dateString(date)
    const tasks = myTasks.value.filter((task) => task.dueDate === dateText)
    const hours = tasks.reduce((sum, task) => sum + Number(task.estimateHours || 0), 0)
    return {
      date: dateText,
      day: pad(date.getDate()),
      month: String(date.getMonth() + 1),
      weekday: ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][date.getDay()],
      isToday: dateText === todayLocal(),
      count: tasks.length,
      hours: Math.round(hours * 10) / 10,
      percent: Math.min(100, tasks.length * 22)
    }
  })
})

const weekDates = computed(() => weekDays.value.map((day) => day.date))

const weekTasks = computed(() =>
  myTasks.value.filter((task) => task.dueDate && weekDates.value.includes(task.dueDate))
)

const weekDoneCount = computed(
  () => weekTasks.value.filter((task) => task.status === 'DONE').length
)

const weekDoneRate = computed(() =>
  weekTasks.value.length ? Math.round((weekDoneCount.value / weekTasks.value.length) * 100) : 0
)

const dayTasks = computed(() =>
  myTasks.value
    .filter((task) => task.dueDate === selectedDate.value)
    .slice()
    .sort((a, b) => {
      const weight: Record<string, number> = { URGENT: 0, HIGH: 1, NORMAL: 2, LOW: 3 }
      return (weight[a.priority] ?? 9) - (weight[b.priority] ?? 9)
    })
)

const dayHours = computed(() =>
  Math.round(dayTasks.value.reduce((sum, task) => sum + Number(task.estimateHours || 0), 0) * 10) / 10
)

const otherDaysWithTasks = computed(() =>
  weekDays.value.filter((day) => day.date !== selectedDate.value && day.count > 0)
)

const selectedDayLabel = computed(() => {
  const day = weekDays.value.find((item) => item.date === selectedDate.value)
  return day ? `${day.month} 月 ${day.day} 日 · ${day.weekday}` : selectedDate.value
})

const rangeLabel = computed(() => {
  const first = weekDays.value[0]
  const last = weekDays.value[6]
  return first && last ? `${first.date} — ${last.date}` : '本周'
})

const capacityText = computed(() => {
  if (!plans.value.length) return ''
  const planned = plans.value.reduce((sum, plan) => sum + Number(plan.plannedHours || 0), 0)
  const capacity = plans.value.reduce((sum, plan) => sum + Number(plan.capacityHours || 0), 0)
  return `${planned} / ${capacity} h`
})

function loadWidth(plan: WeekPlanData) {
  const capacity = Number(plan.capacityHours || 0)
  if (!capacity) return '0%'
  return `${Math.min(100, Math.round((Number(plan.plannedHours || 0) / capacity) * 100))}%`
}

function isOverdue(task: TaskData) {
  if (!task.dueDate || task.status === 'DONE') return false
  return task.dueDate < todayLocal()
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [workbench, mine] = await Promise.all([
      reportApi.workbench(),
      taskApi.mine({ limit: 100 }).catch(() => [])
    ])
    plans.value = workbench.weekPlans || []
    weekStart.value = workbench.weekStart || ''
    today.value = workbench.today || todayLocal()
    myTasks.value = ((mine as TaskData[]) || []).filter((task) => !!task.dueDate)

    const todayText = today.value
    selectedDate.value = weekDates.value.includes(todayText) ? todayText : weekDates.value[0]
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '计划加载失败'
  } finally {
    loading.value = false
  }
}

async function openDetail(task: TaskData) {
  detail.value = { ...task }
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = (await taskApi.detail(task.id, task.projectId)) as TaskDetailData
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '任务详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

function goTaskBoard() {
  detailVisible.value = false
  router.push('/tasks')
}

onMounted(load)
</script>

<style scoped>
.plan-week {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
}

.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}

.head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.sub {
  margin: 7px 0 0;
  max-width: 620px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}

.head-stats {
  display: flex;
  align-items: stretch;
  gap: 10px;
  flex: none;
}

.head-stat {
  min-width: 108px;
  padding: 10px 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}

.head-stat strong {
  display: block;
  color: var(--tc-text);
  font-size: 20px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.head-stat span {
  display: block;
  margin-top: 3px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

/* ---------- 一周日期看板 ---------- */
.week-board {
  padding: 18px 20px 20px;
  border-radius: var(--tc-radius);
  background: var(--tc-ink);
  color: var(--tc-ink-text);
}

.week-board .eyebrow {
  color: var(--tc-ink-muted);
}

.week-board-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.week-board-head h2 {
  margin: 0;
  color: var(--tc-ink-text);
  font-size: 17px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.week-board-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--tc-ink-muted);
  font-size: 11px;
}

.badge {
  padding: 2px 7px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 999px;
  color: var(--tc-ink-text);
  font-size: 10px;
}

.dot-sep {
  opacity: 0.5;
}

.week-days {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
}

.day-card {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 11px 11px;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 7px;
  background: rgba(255, 255, 255, 0.03);
  color: var(--tc-ink-text);
  text-align: left;
  cursor: pointer;
  transition: border-color 140ms ease, background 140ms ease;
}

.day-card:hover {
  border-color: rgba(255, 255, 255, 0.3);
  background: rgba(255, 255, 255, 0.07);
}

.day-card.active {
  border-color: var(--tc-accent);
  background: rgba(255, 255, 255, 0.1);
}

.day-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--tc-ink-muted);
  font-size: 10.5px;
}

.today-tag {
  color: var(--tc-accent);
  font-weight: 600;
}

.day-card strong {
  font-size: 21px;
  font-weight: 600;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.day-month {
  color: var(--tc-ink-muted);
  font-size: 10px;
}

.day-count {
  display: flex;
  justify-content: space-between;
  margin-top: 6px;
  color: var(--tc-ink-muted);
  font-size: 10px;
}

.day-bar {
  height: 3px;
  margin-top: 5px;
  overflow: hidden;
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.12);
}

.day-bar i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--tc-accent);
}

/* ---------- 日计划 / 周计划 ---------- */
.columns {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(300px, 1fr);
  gap: 16px;
  align-items: start;
}

.side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel {
  padding: 18px 20px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}

.panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 12px;
}

.panel-head h2,
.note h2 {
  margin: 0;
  color: var(--tc-text);
  font-size: 15px;
  font-weight: 600;
}

.panel-sub {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}

.link {
  flex: none;
  color: var(--tc-text-secondary);
  font-size: 11px;
  text-decoration: none;
}

.link:hover {
  color: var(--tc-primary);
  text-decoration: underline;
}

/* ---------- 任务卡片 ---------- */
.task-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.empty-extra {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  margin-top: -8px;
}

.empty-extra p {
  margin: 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}

.empty-days {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 6px;
  margin-bottom: 4px;
}

.empty-day {
  padding: 5px 10px;
  border: 1px solid var(--tc-border);
  border-radius: 999px;
  background: var(--tc-surface);
  color: var(--tc-text-secondary);
  font-size: 11px;
  cursor: pointer;
}

.empty-day:hover {
  border-color: var(--tc-primary);
  color: var(--tc-primary);
}

.task-card {
  padding: 13px 14px;
  border: 1px solid var(--tc-border);
  border-radius: 7px;
  background: var(--tc-bg);
  cursor: pointer;
  transition: border-color 140ms ease, transform 140ms ease;
}

.task-card:hover {
  border-color: var(--tc-primary);
  transform: translateY(-1px);
}

.task-card-top {
  display: flex;
  align-items: center;
  gap: 8px;
}

.task-no {
  color: var(--tc-text-muted);
  font-size: 10.5px;
  font-variant-numeric: tabular-nums;
}

.task-status {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.task-status.done {
  color: var(--tc-success);
}

.task-status.doing {
  color: var(--tc-primary);
}

.task-card h3 {
  margin: 7px 0 4px;
  color: var(--tc-text);
  font-size: 14px;
  font-weight: 600;
}

.task-meta {
  margin: 0;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
}

.task-foot {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 9px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.task-foot .el-button {
  margin-left: auto;
}

.status-dot {
  width: 6px;
  height: 6px;
  flex: none;
  border-radius: 50%;
  background: var(--tc-text-muted);
}

.status-dot.doing {
  background: var(--tc-primary);
}

.status-dot.submitted {
  background: var(--tc-warning);
}

.status-dot.done {
  background: var(--tc-success);
}

.status-dot.blocked,
.status-dot.rejected {
  background: var(--tc-danger);
}

.due-danger {
  color: var(--tc-danger);
  font-weight: 500;
}

/* ---------- 本周计划 ---------- */
.week-plan + .week-plan {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px dashed var(--tc-border);
}

.week-plan-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.week-plan-head strong {
  color: var(--tc-text);
  font-size: 13px;
  font-weight: 600;
}

.week-plan-content {
  margin: 6px 0 9px;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
  line-height: 1.6;
}

.week-plan-hours {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--tc-text-muted);
  font-size: 10px;
}

.bar {
  flex: 1;
  height: 4px;
  overflow: hidden;
  border-radius: 2px;
  background: var(--tc-surface-2);
}

.bar i {
  display: block;
  height: 100%;
  background: var(--tc-primary);
}

.mono {
  font-variant-numeric: tabular-nums;
}

.week-plan-items {
  margin: 8px 0 0;
  padding: 0;
  list-style: none;
}

.week-plan-items li {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 4px 0;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
}

.week-plan-items .title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.week-plan-items .item-meta {
  flex: none;
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 10px;
}

.no-item {
  color: var(--tc-text-muted) !important;
  font-size: 11px !important;
}

/* ---------- 说明 ---------- */
.note ul {
  margin: 10px 0 0;
  padding-left: 16px;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
  line-height: 1.9;
}

/* ---------- 任务详情 ---------- */
.task-detail {
  min-height: 120px;
}

.detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.detail-head h2 {
  margin: 10px 0 4px;
  color: var(--tc-text);
  font-size: 20px;
  font-weight: 600;
}

.detail-project {
  margin: 0 0 16px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}

.detail-desc {
  margin-top: 4px;
}

.pre-line {
  white-space: pre-line;
}

.conditions {
  margin-top: 18px;
}

.conditions h3 {
  margin: 0 0 8px;
  font-size: 13px;
}

.conditions ul {
  margin: 0;
  padding: 0;
  list-style: none;
}

.conditions li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 0;
  border-top: 1px solid var(--tc-surface-2);
  color: var(--tc-text-secondary);
  font-size: 12px;
}

.conditions .check {
  display: grid;
  width: 16px;
  height: 16px;
  flex: none;
  place-items: center;
  border: 1px solid var(--tc-border);
  border-radius: 3px;
  color: #fff;
  font-size: 11px;
}

.conditions .check.checked {
  border-color: var(--tc-success);
  background: var(--tc-success);
}

.conditions em {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 10px;
  font-style: normal;
}

.drawer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 22px;
}

@media (max-width: 1100px) {
  .head {
    align-items: flex-start;
    flex-direction: column;
  }

  .columns {
    grid-template-columns: 1fr;
  }

  .head-stats {
    width: 100%;
  }

  .head-stat {
    flex: 1;
  }
}

@media (max-width: 760px) {
  .week-days {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .head-stats {
    flex-wrap: wrap;
  }
}
</style>
