<template>
  <div class="project-list">
    <header class="head">
      <div>
        <h1>项目</h1>
        <p class="sub">共 {{ rows.length }} 个项目；同一人在不同项目角色不同，观察员只读，负责人可配置项目角色</p>
      </div>
      <div class="head-actions">
        <el-button @click="router.push('/team/templates')">项目模板</el-button>
        <el-button v-if="perm.hasPerm('team:project:create')" type="primary" @click="router.push('/projects/create')">
          新建项目
        </el-button>
      </div>
    </header>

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
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="canConfigRoles(row)" link type="primary" @click="router.push(`/projects/${row.id}/roles`)">
            角色配置
          </el-button>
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
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { projectApi } from '@/api'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'
import { useUserStore } from '@/stores/user'

/**
 * 项目列表：团队内全部项目的进度视图。
 *
 * 数据源 GET /api/projects 已经带 phaseCount、taskCount、doneTaskCount，
 * 进度直接算，不再为每行单独打统计接口（N+1 是这类列表最常见的性能坑）。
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

function canConfigRoles(row: ProjectRow) {
  if (perm.hasPerm('team:role:manage')) {
    return true
  }
  const roles = userStore.user?.projectRoles?.find((item) => String(item.projectId) === String(row.id))?.roles || []
  return roles.includes('PROJECT_LEAD')
}

function myRoles(row: ProjectRow) {
  return userStore.user?.projectRoles?.find((item) => String(item.projectId) === String(row.id))?.roles || []
}

function projectRoleLabel(role: string) {
  return { PROJECT_LEAD: '项目负责人', PROJECT_MEMBER: '项目成员', PROJECT_VIEWER: '项目观察员' }[role] || role
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    rows.value = ((await projectApi.list()) as ProjectRow[]) || []
    const maxPage = Math.max(1, Math.ceil(filtered.value.length / pageSize.value))
    if (page.value > maxPage) page.value = maxPage
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '项目列表加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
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
.head-actions {
  display: flex;
  gap: 8px;
}
.muted-action {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.sub {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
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
.code {
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.period {
  white-space: nowrap;
  font-size: 11.5px;
}
.goal {
  overflow: hidden;
  margin: 4px 0 0;
  color: var(--tc-text-secondary);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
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
</style>
