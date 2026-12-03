<template>
  <div class="project-list">
    <header class="head">
      <div>
        <h1>项目</h1>
        <p class="sub">
          按任务推进；进入看板查看任务与进度。
        </p>
      </div>
      <div class="head-actions">
        <el-button v-perm="'team:project:create'" type="primary" @click="router.push('/projects/create')">
          新建项目
        </el-button>
      </div>
    </header>

    <div class="view-bar">
      <div class="view-tabs" role="tablist" aria-label="项目视图">
        <button
          type="button"
          role="tab"
          :aria-selected="viewMode === 'mine'"
          :class="{ active: viewMode === 'mine' }"
          @click="viewMode = 'mine'"
        >
          {{ isOwner ? '项目总览' : '我的项目' }}
        </button>
        <button
          type="button"
          role="tab"
          :aria-selected="viewMode === 'all'"
          :class="{ active: viewMode === 'all' }"
          @click="viewMode = 'all'"
        >
          全部项目
        </button>
      </div>
      <div class="view-stats">
        <span><strong>{{ myProjects.length }}</strong> {{ isOwner ? '个项目' : '我参与' }}</span>
        <span><strong>{{ leadCount }}</strong> 我负责</span>
        <span><strong>{{ verifyCount }}</strong> 我的待办</span>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <template v-if="viewMode === 'mine'">
      <section v-loading="loading" class="project-panel">
        <header class="panel-head">
          <div>
            <h2>{{ isOwner ? '全部项目' : '我参与的项目' }}</h2>
            <p>按项目编号排序，点击行进入任务看板。</p>
          </div>
          <el-input
            v-model="keyword"
            placeholder="搜索项目名称或编号"
            clearable
            class="panel-search"
          />
        </header>

        <div v-if="filteredMine.length" class="project-rows">
          <article
            v-for="row in filteredMine"
            :key="row.id"
            class="project-row"
            role="button"
            tabindex="0"
            @click="openBoard(row)"
            @keydown.enter="openBoard(row)"
          >
            <div class="row-main">
              <div class="row-title">
                <h3>{{ row.projectName }}</h3>
                <el-tag size="small" :type="roleMeta(row).type" effect="plain">{{ roleMeta(row).label }}</el-tag>
              </div>
              <p class="goal">{{ row.goal || '还没有填写项目目标' }}</p>
              <div class="row-meta">
                <span class="code">{{ row.projectCode }}</span>
                <span>{{ industryLabel(row.industry) }}</span>
                <span>负责人 {{ row.ownerName || '未设' }}</span>
                <span>{{ row.taskCount || 0 }} 任务</span>
              </div>
            </div>

            <div class="row-progress">
              <div class="progress-label">
                <span>{{ row.doneTaskCount || 0 }} / {{ row.taskCount || 0 }} 任务</span>
                <strong>{{ progressOf(row) }}%</strong>
              </div>
              <el-progress
                :percentage="progressOf(row)"
                :stroke-width="5"
                :show-text="false"
                :color="progressOf(row) >= 80 ? 'var(--tc-success)' : 'var(--tc-primary)'"
              />
            </div>

            <div class="row-action">
              <el-button size="small" @click.stop="openBoard(row)">看板</el-button>
            </div>
          </article>
        </div>
        <el-empty v-else-if="!loading" description="没有匹配的项目" />
      </section>

      <section v-if="filteredOthers.length" class="project-panel other-panel">
        <header class="panel-head">
          <div>
            <h2>团队其他项目</h2>
            <p>还没有分配项目角色，只能查看基础信息。</p>
          </div>
          <span class="panel-count">{{ filteredOthers.length }} 个</span>
        </header>
        <div class="project-rows">
          <article v-for="row in filteredOthers" :key="row.id" class="project-row muted">
            <div class="row-main">
              <div class="row-title">
                <h3>{{ row.projectName }}</h3>
                <el-tag size="small" type="info" effect="plain">未加入</el-tag>
              </div>
              <p class="goal">{{ row.goal || '还没有填写项目目标' }}</p>
              <div class="row-meta">
                <span class="code">{{ row.projectCode }}</span>
                <span>{{ industryLabel(row.industry) }}</span>
                <span>负责人 {{ row.ownerName || '未设' }}</span>
              </div>
            </div>
            <div class="row-progress">
              <div class="progress-label">
                <span>{{ row.taskCount || 0 }} 项任务</span>
                <strong>{{ progressOf(row) }}%</strong>
              </div>
              <el-progress
                :percentage="progressOf(row)"
                :stroke-width="5"
                :show-text="false"
                color="var(--tc-border-strong)"
              />
            </div>
            <div class="row-action"><span class="muted-action">只读</span></div>
          </article>
        </div>
      </section>
    </template>

    <template v-else>
      <section class="toolbar">
        <el-input
          v-model="keyword"
          placeholder="搜索项目名称或编号"
          clearable
          class="search"
        />
        <el-radio-group v-model="statusFilter" size="default">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="ACTIVE">进行中</el-radio-button>
          <el-radio-button value="COMPLETED">已完成</el-radio-button>
          <el-radio-button value="ARCHIVED">已归档</el-radio-button>
        </el-radio-group>
        <span class="count">{{ filtered.length }} 个结果</span>
      </section>

      <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
        <template #default>
          <el-button size="small" @click="load">重试</el-button>
        </template>
      </el-alert>

      <el-table
        v-loading="loading"
        :data="paged"
        row-key="id"
        class="table"
        empty-text="没有符合条件的项目"
      >
        <el-table-column label="项目" min-width="240">
          <template #default="{ row }">
            <div class="project-cell">
              <strong>{{ row.projectName }}</strong>
              <span class="code">{{ row.projectCode }}</span>
            </div>
            <p class="goal">{{ row.goal }}</p>
          </template>
        </el-table-column>
        <el-table-column label="进度" width="170">
          <template #default="{ row }">
            <div class="progress-cell">
              <el-progress
                :percentage="progressOf(row)"
                :stroke-width="5"
                :show-text="false"
                :color="progressOf(row) >= 80 ? 'var(--tc-success)' : 'var(--tc-primary)'"
              />
              <span>{{ row.doneTaskCount }} / {{ row.taskCount }} 任务</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="taskCount" label="任务" width="72" align="center" />
        <el-table-column prop="ownerName" label="负责人" width="96" />
        <el-table-column label="我的角色" width="140">
          <template #default="{ row }">
            <div v-if="myRoles(row).length" class="role-tags">
              <el-tag v-for="role in myRoles(row)" :key="role" size="small" effect="plain">
                {{ projectRoleLabel(role) }}
              </el-tag>
            </div>
            <el-tag v-else-if="isOwner" size="small" type="info" effect="plain">团队项目</el-tag>
            <span v-else class="muted-action">未加入</span>
          </template>
        </el-table-column>
        <el-table-column label="周期" width="202">
          <template #default="{ row }">
            <span class="mono period">{{ row.startDate }} → {{ row.endDate }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <el-tag size="small" :type="statusMeta(row.status).type">
              {{ statusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canOpenProject(row)" link type="primary" @click="openBoard(row)">看板</el-button>
            <span v-else class="muted-action">只读</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :page-sizes="[8, 15, 30]"
          :total="filtered.length"
          layout="total, sizes, prev, pager, next"
          background
        />
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { projectApi, taskApi } from '@/api'
import { HttpError, tokenStore } from '@/api/http'
import { useUserStore } from '@/stores/user'

/**
 * 项目列表：卡片视图展示我的项目与团队其他项目，不再有项目模板入口。
 *
 * 数据源 GET /api/projects 已带 phaseCount、taskCount、doneTaskCount，
 * 卡片进度直接算，不为每张卡片单独打统计接口。
 */
interface ProjectRow {
  id: string
  projectCode: string
  projectName: string
  goal?: string
  industry?: string
  ownerName?: string
  startDate?: string
  endDate?: string
  status: string
  phaseCount?: number
  taskCount?: number
  doneTaskCount?: number
}

const userStore = useUserStore()
const router = useRouter()
const loading = ref(true)
const error = ref('')
const rows = ref<ProjectRow[]>([])
const keyword = ref('')
const statusFilter = ref('')
const page = ref(1)
const pageSize = ref(8)
const viewMode = ref<'mine' | 'all'>('mine')
const verifyCount = ref(0)
// BOSS 对本租户所有项目有兜底管理权，项目页不再按“是否加入”限制
const isOwner = computed(() => userStore.teamRole === 'OWNER' || userStore.teamRole === 'TENANT_OWNER')

const filtered = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  return rows.value.filter((row) => {
    const matchStatus = !statusFilter.value || row.status === statusFilter.value
    const matchText =
      !text ||
      row.projectName.toLowerCase().includes(text) ||
      row.projectCode.toLowerCase().includes(text)
    return matchStatus && matchText
  })
})

const myProjects = computed(() => {
  // BOSS 对本租户所有项目有兜底管理权；普通成员只看自己参与的项目
  return rows.value
    .filter((row) => isOwner.value || myRoles(row).length > 0)
    .slice()
    .sort((a, b) => a.projectCode.localeCompare(b.projectCode))
})
const otherProjects = computed(() => [] as ProjectRow[])
const filteredMine = computed(() => filterByKeyword(myProjects.value))
const filteredOthers = computed(() => filterByKeyword(otherProjects.value))
const leadCount = computed(() =>
  myProjects.value.filter(
    (row) => myRoles(row).includes('PROJECT_LEAD') || row.ownerName === userStore.displayName
  ).length
)

function filterByKeyword(list: ProjectRow[]) {
  const text = keyword.value.trim().toLowerCase()
  if (!text) return list
  return list.filter(
    (row) => row.projectName.toLowerCase().includes(text) || row.projectCode.toLowerCase().includes(text)
  )
}

const paged = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

watch([keyword, statusFilter], () => {
  page.value = 1
})

const STATUS_META: Record<string, { label: string; type: 'success' | 'info' | 'warning' | 'danger' }> = {
  ACTIVE: { label: '进行中', type: 'success' },
  COMPLETED: { label: '已完成', type: 'info' },
  ARCHIVED: { label: '已归档', type: 'warning' },
  PAUSED: { label: '已暂停', type: 'danger' }
}

function statusMeta(status: string) {
  return STATUS_META[status] || { label: status, type: 'info' as const }
}

function progressOf(row: ProjectRow) {
  const total = row.taskCount || 0
  if (!total) return 0
  return Math.round(((row.doneTaskCount || 0) / total) * 100)
}

function industryLabel(industry?: string) {
  return (
    {
      SOFTWARE: '软件项目',
      ENGINEERING: '工程项目',
      LEGAL: '法律项目',
      ECONOMIC: '经济项目',
      THESIS: '期末设计',
      CUSTOM: '自定义'
    } as Record<string, string>
  )[industry || ''] || industry || '未设类型'
}

function myRoles(row: ProjectRow) {
  return userStore.user?.projectRoles?.find((item) => String(item.projectId) === String(row.id))?.roles || []
}

function projectRoleLabel(role: string) {
  return (
    { PROJECT_LEAD: '项目负责人', PROJECT_MEMBER: '项目成员' } as Record<string, string>
  )[role] || role
}

function roleMeta(row: ProjectRow) {
  const roles = myRoles(row)
  if (roles.includes('PROJECT_LEAD')) return { label: '我负责', type: 'warning' as const }
  if (roles.includes('PROJECT_MEMBER')) return { label: '我参与', type: 'success' as const }
  // BOSS 可管理全部项目，不再显示“未加入”造成误导
  if (isOwner.value) return { label: '团队项目', type: 'info' as const }
  return { label: '未加入', type: 'info' as const }
}

function canOpenProject(row: ProjectRow) {
  return isOwner.value || myRoles(row).length > 0
}

function openBoard(row: ProjectRow) {
  if (!canOpenProject(row)) return
  tokenStore.saveProject(row.id)
  router.push({ path: '/tasks', query: { projectId: row.id } })
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [list, myTasks] = await Promise.all([
      projectApi.list(),
      taskApi.mine({ limit: 100 }).catch(() => [])
    ])
    rows.value = (list as ProjectRow[]) || []
    const tasks = Array.isArray(myTasks) ? (myTasks as Array<{ status?: string }>) : []
    verifyCount.value = tasks.filter((task) => task.status !== 'DONE').length
    const maxPage = Math.max(1, Math.ceil(filtered.value.length / pageSize.value))
    if (page.value > maxPage) page.value = maxPage
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '项目列表加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  if (!userStore.user) await userStore.fetchProfile().catch(() => undefined)
  await load()
})
</script>

<style scoped>
.project-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}

.head h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.2;
}

.sub {
  max-width: 720px;
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.head-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* 视图切换与一行事实，不再使用四张指标卡 */
.view-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding-bottom: 2px;
}

.view-tabs {
  display: inline-flex;
  gap: 2px;
  padding: 3px;
  border-radius: 8px;
  background: var(--tc-surface-3);
}

.view-tabs button {
  padding: 6px 13px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--tc-text-secondary);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: background-color 150ms ease, color 150ms ease;
}

.view-tabs button:hover {
  color: var(--tc-text);
}

.view-tabs button.active {
  background: var(--tc-surface);
  color: var(--tc-text);
  font-weight: 500;
  box-shadow: var(--tc-shadow);
}

.view-stats {
  display: flex;
  align-items: center;
  gap: 18px;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.view-stats span {
  display: inline-flex;
  align-items: baseline;
  gap: 5px;
  white-space: nowrap;
}

.view-stats strong {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 13px;
  font-weight: 500;
}

/* 项目行：一屏能扫完，信息按列对齐 */
.project-panel {
  overflow: hidden;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 15px 20px;
  border-bottom: 1px solid var(--tc-border);
}

.panel-head h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}

.panel-head p {
  margin: 3px 0 0;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.panel-search {
  width: 240px;
  flex: none;
}

.panel-count {
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.project-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 190px 142px;
  align-items: center;
  gap: 28px;
  padding: 16px 20px;
  border-top: 1px solid var(--tc-border);
  cursor: pointer;
  transition: background-color 150ms ease;
}

.project-rows > .project-row:first-child {
  border-top: 0;
}

.project-row:hover,
.project-row:focus-visible {
  background: var(--tc-surface-2);
  outline: none;
}

.project-row:focus-visible {
  box-shadow: inset 2px 0 0 var(--tc-primary);
}

.project-row.muted {
  cursor: default;
}

.project-row.muted:hover {
  background: var(--tc-surface);
}

.row-main {
  min-width: 0;
}

.row-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.row-title h3 {
  overflow: hidden;
  margin: 0;
  color: var(--tc-text);
  font-size: 14.5px;
  font-weight: 600;
  letter-spacing: -0.01em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-title .el-tag {
  flex: none;
}

.goal {
  overflow: hidden;
  margin: 5px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0 7px;
  margin-top: 7px;
  color: var(--tc-text-muted);
  font-size: 11px;
}

.row-meta span {
  white-space: nowrap;
}

.row-meta span + span::before {
  content: '·';
  margin-right: 7px;
  color: var(--tc-border-strong);
}

.row-meta .code {
  font-family: var(--tc-font-figure);
  font-size: 10px;
}

.row-progress {
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}

.progress-label {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}

.progress-label strong {
  color: var(--tc-text-secondary);
  font-family: var(--tc-font-figure);
  font-size: 11.5px;
  font-weight: 500;
}

.row-action {
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.muted-action {
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.other-panel .project-row {
  opacity: 0.88;
}

/* 全部项目：筛选条 + 表 */
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}

.search {
  max-width: 260px;
}

.count {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.table {
  overflow: hidden;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
}

.pager {
  display: flex;
  justify-content: flex-end;
}

.project-cell {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.project-cell strong {
  font-size: 13px;
  font-weight: 600;
}

.project-cell .goal {
  margin-top: 3px;
}

.period {
  white-space: nowrap;
  font-size: 11px;
}

.progress-cell {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.progress-cell span {
  color: var(--tc-text-muted);
  font-size: 10px;
}

.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

@media (max-width: 1080px) {
  .project-row {
    grid-template-columns: minmax(0, 1fr) 160px 136px;
    gap: 20px;
  }
  .head {
    flex-direction: column;
  }
}

@media (max-width: 760px) {
  .view-bar {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }
  .view-stats {
    flex-wrap: wrap;
    gap: 12px;
  }
  .panel-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }
  .panel-search {
    width: 100%;
  }
  .project-row {
    grid-template-columns: 1fr;
    gap: 12px;
    align-items: start;
  }
  .row-progress {
    max-width: 320px;
  }
  .row-action {
    justify-content: flex-start;
  }
  .toolbar {
    flex-wrap: wrap;
  }
  .search {
    max-width: none;
    flex: 1 1 100%;
  }
  .count {
    margin-left: 0;
  }
}
</style>