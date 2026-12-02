<template>
  <div class="project-list">
    <header class="head">
      <div>
        <p class="eyebrow">PROJECTS</p>
        <h1>项目</h1>
        <p class="sub">
          我参与的全部项目。每个项目一套独立的角色、权限与菜单；同一个我在不同项目里角色不同，权限也不同。
        </p>
      </div>
      <div class="head-actions">
        <el-button @click="exportProjects">导出</el-button>
        <el-button @click="router.push('/team/templates')">项目模板</el-button>
        <el-button v-if="perm.hasPerm('team:project:create')" type="primary" @click="router.push('/projects/create')">
          新建项目
        </el-button>
      </div>
    </header>

    <div class="view-tabs" role="tablist" aria-label="项目视图">
      <button
        type="button"
        role="tab"
        :aria-selected="viewMode === 'mine'"
        :class="{ active: viewMode === 'mine' }"
        @click="viewMode = 'mine'"
      >
        我的项目 <span class="tab-count">{{ myProjects.length }}</span>
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="viewMode === 'all'"
        :class="{ active: viewMode === 'all' }"
        @click="viewMode = 'all'"
      >
        项目与模板 <span class="tab-count">{{ rows.length }}</span>
      </button>
    </div>

    <template v-if="viewMode === 'mine'">
      <section class="metric-grid">
        <article v-for="metric in metrics" :key="metric.label" class="metric">
          <span class="metric-label">{{ metric.label }}</span>
          <strong class="metric-value">{{ metric.value }}</strong>
          <span class="metric-note">{{ metric.note }}</span>
        </article>
      </section>

      <section class="section-head">
        <div>
          <h2>我参与的项目</h2>
          <p>点击卡片进入该项目的任务看板；项目内角色只在该项目生效。</p>
        </div>
        <span class="section-badge">{{ myProjects.length }} 个项目</span>
      </section>

      <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
        <template #default>
          <el-button size="small" @click="load">重试</el-button>
        </template>
      </el-alert>

      <div v-loading="loading" class="mine-grid">
        <article
          v-for="row in filteredMine"
          :key="row.id"
          class="mine-card"
          tabindex="0"
          @click="openBoard(row)"
          @keydown.enter="openBoard(row)"
        >
          <div class="card-top">
            <div>
              <h3>{{ row.projectName }}</h3>
              <span class="code">{{ row.projectCode }} · {{ industryLabel(row.industry) }}</span>
            </div>
            <el-tag size="small" :type="roleMeta(row).type" effect="plain">{{ roleMeta(row).label }}</el-tag>
          </div>
          <p class="goal">{{ row.goal || '还没有填写项目目标' }}</p>
          <div class="progress-head">
            <span>进度 {{ progressOf(row) }}%</span>
            <span>{{ row.doneTaskCount || 0 }} / {{ row.taskCount || 0 }} 任务</span>
          </div>
          <el-progress
            :percentage="progressOf(row)"
            :stroke-width="5"
            :show-text="false"
            :color="progressOf(row) >= 80 ? 'var(--tc-success)' : 'var(--tc-primary)'"
          />
          <div class="card-foot">
            <span>负责人 {{ row.ownerName || '未设' }}</span>
            <span>{{ row.phaseCount || 0 }} 阶段</span>
            <el-button link type="primary" @click.stop="openBoard(row)">进入看板</el-button>
          </div>
        </article>
        <el-empty v-if="!loading && filteredMine.length === 0" description="没有匹配的项目" />
      </div>

      <template v-if="filteredOthers.length">
        <section class="section-head other-head">
          <div>
            <h2>团队其他项目</h2>
            <p>这些项目还没有分配项目角色；加入后可进入任务看板。</p>
          </div>
          <span class="section-badge muted">未加入 {{ filteredOthers.length }} 个</span>
        </section>
        <div class="other-grid">
          <article v-for="row in filteredOthers" :key="row.id" class="mine-card muted">
            <div class="card-top">
              <div>
                <h3>{{ row.projectName }}</h3>
                <span class="code">{{ row.projectCode }} · {{ industryLabel(row.industry) }}</span>
              </div>
              <el-tag size="small" type="info" effect="plain">未加入</el-tag>
            </div>
            <p class="goal">{{ row.goal || '还没有填写项目目标' }}</p>
            <div class="card-foot">
              <span>负责人 {{ row.ownerName || '未设' }}</span>
              <span>{{ row.taskCount || 0 }} 任务</span>
              <span class="muted-action">只读</span>
            </div>
          </article>
        </div>
      </template>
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
        <el-table-column prop="phaseCount" label="阶段" width="72" align="center" />
        <el-table-column prop="ownerName" label="负责人" width="96" />
        <el-table-column label="我的角色" width="170">
          <template #default="{ row }">
            <div v-if="myRoles(row).length" class="role-tags">
              <el-tag v-for="role in myRoles(row)" :key="role" size="small" effect="plain">
                {{ projectRoleLabel(role) }}
              </el-tag>
            </div>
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
        <el-table-column label="操作" width="146" fixed="right">
          <template #default="{ row }">
            <el-button v-if="myRoles(row).length" link type="primary" @click="openBoard(row)">看板</el-button>
            <el-button v-if="canConfigRoles(row)" link type="primary" @click="router.push(`/projects/${row.id}/roles`)">
              角色配置
            </el-button>
            <span v-else-if="!myRoles(row).length" class="muted-action">只读</span>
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
import { usePermissionStore } from '@/stores/permission'
import { useUserStore } from '@/stores/user'

/**
 * 项目列表：原型里的「项目」卡片视图与「项目与模板」表格合并成两个 Tab。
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

const perm = usePermissionStore()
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

const myProjects = computed(() =>
  rows.value
    .filter((row) => myRoles(row).length > 0)
    .slice()
    .sort((a, b) => a.projectCode.localeCompare(b.projectCode))
)
const otherProjects = computed(() =>
  rows.value
    .filter((row) => myRoles(row).length === 0)
    .slice()
    .sort((a, b) => a.projectCode.localeCompare(b.projectCode))
)
const filteredMine = computed(() => filterByKeyword(myProjects.value))
const filteredOthers = computed(() => filterByKeyword(otherProjects.value))

const metrics = computed(() => {
  const roles = myProjects.value.flatMap((row) => myRoles(row))
  const roleTypes = new Set(roles).size
  return [
    { label: '我参与', value: myProjects.value.length, note: `团队共 ${rows.value.length} 个项目` },
    { label: '我负责', value: myProjects.value.filter((row) => myRoles(row).includes('PROJECT_LEAD')).length, note: '可直接验收' },
    { label: '待我验收', value: verifyCount.value, note: '跨项目汇总' },
    { label: '我的角色类型', value: roleTypes, note: '按项目独立计算' }
  ]
})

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

function canConfigRoles(row: ProjectRow) {
  if (perm.hasPerm('team:role:manage')) {
    return true
  }
  return myRoles(row).includes('PROJECT_LEAD')
}

function myRoles(row: ProjectRow) {
  return userStore.user?.projectRoles?.find((item) => String(item.projectId) === String(row.id))?.roles || []
}

function projectRoleLabel(role: string) {
  return (
    { PROJECT_LEAD: '项目负责人', PROJECT_MEMBER: '项目成员', PROJECT_VIEWER: '项目观察员' } as Record<string, string>
  )[role] || role
}

function roleMeta(row: ProjectRow) {
  const roles = myRoles(row)
  if (roles.includes('PROJECT_LEAD')) return { label: '我负责', type: 'warning' as const }
  if (roles.includes('PROJECT_MEMBER')) return { label: '我参与', type: 'success' as const }
  if (roles.includes('PROJECT_VIEWER')) return { label: '我观察', type: 'info' as const }
  return { label: '未加入', type: 'info' as const }
}

function openBoard(row: ProjectRow) {
  if (!myRoles(row).length) return
  tokenStore.saveProject(row.id)
  router.push({ path: '/tasks', query: { projectId: row.id } })
}

function exportProjects() {
  const header = ['项目编号', '项目名称', '我的角色', '负责人', '状态', '任务数', '已完成']
  const lines = rows.value.map((row) => [
    row.projectCode,
    row.projectName,
    myRoles(row).map(projectRoleLabel).join(' / ') || '未加入',
    row.ownerName || '',
    statusMeta(row.status).label,
    String(row.taskCount || 0),
    String(row.doneTaskCount || 0)
  ])
  const csv = [header, ...lines]
    .map((line) => line.map((cell) => `"${String(cell).replaceAll('"', '""')}"`).join(','))
    .join('\n')
  const blob = new Blob([`\uFEFF${csv}`], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `项目清单-${new Date().toISOString().slice(0, 10)}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [list, verifications] = await Promise.all([
      projectApi.list(),
      taskApi.toVerify().catch(() => [])
    ])
    rows.value = (list as ProjectRow[]) || []
    verifyCount.value = Array.isArray(verifications) ? verifications.length : 0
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
  letter-spacing: -0.02em;
}
.sub {
  max-width: 720px;
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}
.head-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.view-tabs {
  display: inline-flex;
  align-self: flex-start;
  gap: 4px;
  padding: 3px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.view-tabs button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--tc-text-secondary);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}
.view-tabs button.active {
  background: var(--tc-primary-soft, #eeecff);
  color: var(--tc-primary);
  font-weight: 600;
}
.tab-count {
  padding: 0 6px;
  border-radius: 99px;
  background: rgba(0, 0, 0, 0.05);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}
.metric {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 13px 15px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.metric-label {
  color: var(--tc-text-secondary);
  font-size: 11px;
}
.metric-value {
  font-family: var(--tc-font-figure);
  font-size: 25px;
  line-height: 1.15;
}
.metric-note {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}
.section-head h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}
.section-head p {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.section-badge {
  padding: 3px 9px;
  border-radius: 99px;
  background: var(--tc-primary-soft, #eeecff);
  color: var(--tc-primary);
  font-size: 10.5px;
}
.section-badge.muted {
  background: rgba(0, 0, 0, 0.04);
  color: var(--tc-text-muted);
}
.other-head {
  margin-top: 4px;
}
.mine-grid,
.other-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.mine-card {
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding: 14px;
  border: 1px solid var(--tc-border);
  border-radius: 9px;
  background: var(--tc-surface);
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease, transform 0.15s ease;
}
.mine-card:hover,
.mine-card:focus-visible {
  border-color: var(--tc-primary-border, #cfc8f5);
  box-shadow: 0 10px 24px -18px rgba(35, 27, 83, 0.35);
  outline: none;
  transform: translateY(-1px);
}
.mine-card.muted {
  cursor: default;
  opacity: 0.78;
}
.mine-card.muted:hover {
  border-color: var(--tc-border);
  box-shadow: none;
  transform: none;
}
.card-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}
.card-top h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}
.code {
  display: inline-block;
  margin-top: 3px;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 9.5px;
}
.card-top .el-tag {
  flex: none;
}
.goal {
  display: -webkit-box;
  overflow: hidden;
  min-height: 34px;
  margin: 0;
  color: var(--tc-text-secondary);
  font-size: 11.5px;
  line-height: 1.5;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.progress-head {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  color: var(--tc-text-muted);
  font-size: 10px;
}
.card-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 9px;
  border-top: 1px solid var(--tc-border);
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.card-foot .el-button {
  margin-left: auto;
}
.muted-action {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 12px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.search {
  max-width: 260px;
}
.count {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.table {
  border: 1px solid var(--tc-border);
  border-radius: 8px;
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
.period {
  white-space: nowrap;
  font-size: 11.5px;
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
@media (max-width: 1100px) {
  .mine-grid,
  .other-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .head {
    align-items: flex-start;
    flex-direction: column;
  }
}
@media (max-width: 720px) {
  .mine-grid,
  .other-grid {
    grid-template-columns: 1fr;
  }
}
</style>
