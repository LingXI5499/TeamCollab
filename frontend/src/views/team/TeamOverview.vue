<template>
  <div class="overview-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">TEAM / OVERVIEW</p>
        <h1>{{ team?.tenantName || '团队概览' }}</h1>
        <p class="sub">把项目进度、成员席位与交付风险放在一页，先看需要动作的地方。</p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="router.push('/projects/create')">新建项目</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <section class="metric-grid">
      <article v-for="metric in metrics" :key="metric.label" class="metric">
        <span class="metric-label">{{ metric.label }}</span>
        <strong class="metric-value">{{ metric.value }}</strong>
        <span class="metric-note">{{ metric.note }}</span>
      </article>
    </section>

    <div class="main-grid">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h2>项目进度</h2>
            <p>按任务完成率排序，低于 30% 的项目需要重点看排期。</p>
          </div>
          <el-button link type="primary" @click="router.push('/projects')">全部项目</el-button>
        </div>
        <div v-loading="loading" class="project-list">
          <button
            v-for="project in sortedProjects"
            :key="project.id"
            type="button"
            class="project-row"
            @click="openProjectRoles(project)"
          >
            <div class="project-main">
              <div class="project-title">
                <b>{{ project.projectName }}</b>
                <span class="mono">{{ project.projectCode }}</span>
              </div>
              <el-progress
                :percentage="progressOf(project)"
                :stroke-width="5"
                :show-text="false"
                :color="progressOf(project) >= 70 ? 'var(--tc-success)' : 'var(--tc-primary)'"
              />
            </div>
            <div class="project-meta">
              <span>{{ project.doneTaskCount || 0 }} / {{ project.taskCount || 0 }} 任务</span>
              <span>{{ project.ownerName || '未设负责人' }}</span>
              <span class="mono">{{ project.endDate || '未设截止' }}</span>
            </div>
          </button>
          <el-empty v-if="!loading && sortedProjects.length === 0" description="还没有项目，先建一个" />
        </div>
      </section>

      <aside class="side">
        <section class="panel">
          <div class="panel-head">
            <div>
              <h2>团队构成</h2>
              <p>团队身份只有三种，观察员属于项目角色。</p>
            </div>
          </div>
          <div class="role-bars">
            <div v-for="item in roleStats" :key="item.role" class="role-bar">
              <div class="role-label">
                <span>{{ item.label }}</span>
                <b>{{ item.count }} 人</b>
              </div>
              <div class="bar-track">
                <span :style="{ width: `${memberTotal ? (item.count / memberTotal) * 100 : 0}%` }" />
              </div>
            </div>
          </div>
          <div class="seat-line">
            <span>席位占用</span>
            <b>{{ team?.seatUsed ?? 0 }} / {{ team?.seatLimit ?? 0 }}</b>
          </div>
          <el-button class="side-action" @click="router.push('/team/members')">管理成员与席位</el-button>
        </section>

        <section class="panel risk-panel">
          <div class="panel-head">
            <div>
              <h2>需要处理</h2>
              <p>待验收与逾期任务，按截止日期排。</p>
            </div>
          </div>
          <div class="risk-list">
            <div class="risk-item">
              <span class="risk-num">{{ workbench?.pendingVerifications?.length || 0 }}</span>
              <div>
                <b>待我验收</b>
                <p>任务已提交，等我给结论</p>
              </div>
              <el-button link type="primary" @click="router.push('/tasks/mine')">去验收</el-button>
            </div>
            <div class="risk-item">
              <span class="risk-num danger">{{ workbench?.overdueTasks?.length || 0 }}</span>
              <div>
                <b>逾期任务</b>
                <p>已过截止日期仍未完成</p>
              </div>
              <el-button link type="primary" @click="router.push('/tasks/mine')">查看</el-button>
            </div>
          </div>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { projectApi, reportApi, teamApi, type WorkbenchData } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

/**
 * 团队概览：把项目、成员、席位、验收与逾期收在一页。
 * 项目进度来自 /api/projects 的聚合字段，风险和待验收复用工作台接口，避免新增统计接口。
 */
interface ProjectRow {
  id: string
  projectCode: string
  projectName: string
  ownerName?: string
  endDate?: string
  status: string
  taskCount?: number
  doneTaskCount?: number
}

interface MemberRow {
  id: string
  teamRole: string
}

interface TeamDetail {
  tenantName: string
  seatLimit?: number
  seatUsed?: number
}

const router = useRouter()
const userStore = useUserStore()
const loading = ref(true)
const error = ref('')
const projects = ref<ProjectRow[]>([])
const members = ref<MemberRow[]>([])
const team = ref<TeamDetail | null>(null)
const workbench = ref<WorkbenchData | null>(null)

const activeProjects = computed(() => projects.value.filter((p) => p.status === 'ACTIVE'))
const sortedProjects = computed(() =>
  [...activeProjects.value].sort((a, b) => progressOf(a) - progressOf(b))
)
const memberTotal = computed(() => members.value.length)
const roleStats = computed(() => [
  { role: 'OWNER', label: '组长 / 所有者', count: members.value.filter((m) => m.teamRole === 'OWNER').length },
  { role: 'ADMIN', label: '团队管理员', count: members.value.filter((m) => m.teamRole === 'ADMIN').length },
  { role: 'MEMBER', label: '团队成员', count: members.value.filter((m) => m.teamRole === 'MEMBER').length }
])

const metrics = computed(() => [
  {
    label: '进行中项目',
    value: String(activeProjects.value.length),
    note: `共 ${projects.value.length} 个项目`
  },
  {
    label: '团队成员',
    value: String(memberTotal.value),
    note: `席位 ${team.value?.seatUsed ?? 0} / ${team.value?.seatLimit ?? 0}`
  },
  {
    label: '本周完成率',
    value: workbench.value && workbench.value.weekTaskTotal
      ? `${Math.round((workbench.value.weekTaskDone / workbench.value.weekTaskTotal) * 100)}%`
      : '—',
    note: workbench.value ? `${workbench.value.weekTaskDone} / ${workbench.value.weekTaskTotal} 个任务` : '暂无本周任务'
  },
  {
    label: '待验收 / 逾期',
    value: `${workbench.value?.pendingVerifications?.length || 0} / ${workbench.value?.overdueTasks?.length || 0}`,
    note: '需要本周处理'
  }
])

function progressOf(project: ProjectRow) {
  const total = project.taskCount || 0
  if (!total) return 0
  return Math.round(((project.doneTaskCount || 0) / total) * 100)
}

function openProjectRoles(project: ProjectRow) {
  router.push(`/projects/${project.id}/roles`)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const tenantId = userStore.currentTenantId
    const [projectList, memberList, teamDetail, workbenchData] = await Promise.all([
      projectApi.list({ limit: 100 }),
      tenantId ? teamApi.members(tenantId) : Promise.resolve([]),
      tenantId ? teamApi.detail(tenantId).catch(() => null) : Promise.resolve(null),
      reportApi.workbench().catch(() => null)
    ])
    projects.value = (projectList as ProjectRow[]) || []
    members.value = (memberList as MemberRow[]) || []
    team.value = teamDetail as TeamDetail | null
    workbench.value = workbenchData
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '团队概览加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.overview-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.head-actions {
  display: flex;
  gap: 8px;
}
.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.metric {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.metric-label {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.metric-value {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 26px;
  font-weight: 500;
}
.metric-note {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.main-grid {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 16px;
}
.panel {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}
.panel-head h2 {
  margin: 0;
  font-size: 15px;
}
.panel-head p {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.project-list {
  display: flex;
  flex-direction: column;
}
.project-row {
  display: flex;
  align-items: center;
  gap: 16px;
  width: 100%;
  padding: 11px 4px;
  border: 0;
  border-top: 1px solid var(--tc-border);
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.project-row:hover {
  background: var(--tc-surface-2);
}
.project-main {
  flex: 1;
  min-width: 0;
}
.project-title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 6px;
}
.project-title b {
  font-size: 12.5px;
  font-weight: 600;
}
.project-meta {
  display: flex;
  flex: none;
  flex-direction: column;
  gap: 2px;
  width: 130px;
  color: var(--tc-text-muted);
  font-size: 10px;
  text-align: right;
}
.mono {
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.role-bars {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.role-label {
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
  color: var(--tc-text-secondary);
  font-size: 11px;
}
.role-label b {
  color: var(--tc-text);
  font-weight: 500;
}
.bar-track {
  height: 5px;
  overflow: hidden;
  border-radius: 3px;
  background: var(--tc-surface-2);
}
.bar-track span {
  display: block;
  height: 100%;
  border-radius: 3px;
  background: var(--tc-accent);
}
.seat-line {
  display: flex;
  justify-content: space-between;
  margin: 14px 0 8px;
  padding-top: 10px;
  border-top: 1px solid var(--tc-border);
  color: var(--tc-text-secondary);
  font-size: 11px;
}
.side-action {
  width: 100%;
}
.risk-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.risk-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  border: 1px solid var(--tc-border);
  border-radius: 6px;
}
.risk-num {
  width: 34px;
  color: var(--tc-primary);
  font-family: var(--tc-font-figure);
  font-size: 22px;
  text-align: center;
}
.risk-num.danger {
  color: var(--tc-danger);
}
.risk-item b {
  font-size: 12px;
}
.risk-item p {
  margin: 2px 0 0;
  color: var(--tc-text-muted);
  font-size: 10px;
}
.risk-item .el-button {
  margin-left: auto;
}
@media (max-width: 1100px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .main-grid {
    grid-template-columns: 1fr;
  }
}
</style>
