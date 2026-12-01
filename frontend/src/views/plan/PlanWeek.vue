<template>
  <div class="plan-week">
    <header class="head">
      <div>
        <p class="eyebrow">WEEK PLAN</p>
        <h1>周 / 日计划</h1>
        <p class="sub">以周计划为主线，日计划从周计划生成；本周 {{ weekStart }} 起</p>
      </div>
      <el-tag v-if="capacityText" size="large" effect="plain">{{ capacityText }}</el-tag>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <div v-loading="loading" class="columns">
      <section class="panel">
        <div class="panel-head">
          <h2>本周计划</h2>
          <span class="meta">{{ plans.length }} 份</span>
        </div>
        <el-empty v-if="!loading && !plans.length" description="本周还没有周计划" />

        <article v-for="plan in plans" :key="plan.id" class="plan">
          <div class="plan-head">
            <div>
              <strong>{{ plan.projectName }}</strong>
              <el-tag size="small" :type="plan.status === 'PUBLISHED' ? 'success' : 'info'">
                {{ plan.status === 'PUBLISHED' ? '已发布' : '已提交' }}
              </el-tag>
            </div>
            <span class="mono">{{ plan.weekStart }} → {{ plan.weekEnd }}</span>
          </div>
          <p class="content">{{ plan.content || '未填写本周重点' }}</p>
          <div class="hours-row">
            <span>计划工时</span>
            <div class="bar">
              <i :style="{ width: loadWidth(plan) }"></i>
            </div>
            <span class="mono">{{ plan.plannedHours }} / {{ plan.capacityHours }} h</span>
          </div>
          <ul class="items">
            <li v-for="item in plan.items" :key="item.id">
              <span class="status-dot" :class="item.taskStatus.toLowerCase()"></span>
              <span class="title" :class="{ done: item.taskStatus === 'DONE' }">{{ item.taskTitle }}</span>
              <span class="item-meta">{{ statusLabel(item.taskStatus) }} · {{ item.plannedHours }}h</span>
            </li>
            <li v-if="!plan.items?.length" class="no-item">还没有任务排入本周</li>
          </ul>
        </article>
      </section>

      <aside class="side">
        <section class="panel">
          <div class="panel-head">
            <h2>今日安排</h2>
            <span class="meta">{{ today || '-' }}</span>
          </div>
          <template v-if="todayPlan && todayPlan.items?.length">
            <ul class="items">
              <li v-for="item in todayPlan.items" :key="item.id">
                <span class="status-dot" :class="item.taskStatus.toLowerCase()"></span>
                <span class="title" :class="{ done: item.taskStatus === 'DONE' }">{{ item.taskTitle }}</span>
                <span class="item-meta">{{ item.plannedHours }}h</span>
              </li>
            </ul>
          </template>
          <p v-else class="empty-line">今天还没有生成日计划。</p>
        </section>

        <section class="panel note">
          <h2>计划口径</h2>
          <ul>
            <li>周计划按「周一起算」，跨项目各一份。</li>
            <li>日计划从周计划生成，提交后当天锁定。</li>
            <li>工时口径：计划工时 vs 本周可投入工时。</li>
          </ul>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { reportApi, type WeekPlanData, type WorkbenchData } from '@/api'
import { HttpError } from '@/api/http'

/**
 * 周计划页：直接复用工作台聚合接口里的 weekPlans / todayPlan。
 * 计划列表接口需要项目级权限（project:plan:view），
 * 而"看自己的计划"属于团队域能力，不该被项目上下文卡住。
 */
const loading = ref(true)
const error = ref('')
const plans = ref<WeekPlanData[]>([])
const todayPlan = ref<WorkbenchData['todayPlan']>(null)
const weekStart = ref('')
const today = ref('')

const capacityText = computed(() => {
  if (!plans.value.length) return ''
  const planned = plans.value.reduce((sum, p) => sum + Number(p.plannedHours || 0), 0)
  const capacity = plans.value.reduce((sum, p) => sum + Number(p.capacityHours || 0), 0)
  return `本周投入 ${planned} / ${capacity} h`
})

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

function loadWidth(plan: WeekPlanData) {
  const capacity = Number(plan.capacityHours || 0)
  if (!capacity) return '0%'
  return `${Math.min(100, Math.round((Number(plan.plannedHours || 0) / capacity) * 100))}%`
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await reportApi.workbench()
    plans.value = data.weekPlans || []
    todayPlan.value = data.todayPlan
    weekStart.value = data.weekStart
    today.value = data.today
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '计划加载失败'
  } finally {
    loading.value = false
  }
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
  gap: 20px;
}
.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.columns {
  display: grid;
  grid-template-columns: minmax(0, 1.7fr) minmax(260px, 1fr);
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
  margin-bottom: 14px;
}
.panel-head h2,
.note h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}
.meta {
  color: var(--tc-text-muted);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}
.plan + .plan {
  margin-top: 18px;
  padding-top: 18px;
  border-top: 1px dashed var(--tc-border);
}
.plan-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.plan-head strong {
  margin-right: 8px;
  font-size: 14px;
}
.plan-head .mono {
  color: var(--tc-text-muted);
  font-size: 10px;
}
.content {
  margin: 8px 0 12px;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.hours-row {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--tc-text-secondary);
  font-size: 11px;
}
.bar {
  flex: 1;
  height: 4px;
  overflow: hidden;
  border-radius: 2px;
  background: #eef2f7;
}
.bar i {
  display: block;
  height: 100%;
  background: var(--tc-primary);
}
.items {
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
}
.items li {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 7px 0;
  border-top: 1px solid #f1f5f9;
  font-size: 13px;
}
.status-dot {
  width: 6px;
  height: 6px;
  flex: none;
  border-radius: 50%;
  background: var(--tc-text-muted);
}
.status-dot.done {
  background: var(--tc-success);
}
.status-dot.submitted {
  background: var(--tc-warning);
}
.status-dot.doing {
  background: var(--tc-primary);
}
.title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.title.done {
  color: var(--tc-text-muted);
  text-decoration: line-through;
}
.item-meta {
  flex: none;
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.no-item,
.empty-line {
  margin: 0;
  padding: 6px 0;
  color: var(--tc-text-muted);
  font-size: 12px;
}
.note ul {
  margin: 10px 0 0;
  padding-left: 16px;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.9;
}
@media (max-width: 1000px) {
  .columns {
    grid-template-columns: 1fr;
  }
}
</style>
