<template>
  <div class="member-list">
    <header class="head">
      <div>
        <p class="eyebrow">TEAM & SEATS</p>
        <h1>成员与席位</h1>
        <p class="sub">团队 {{ members.length }} 人，其中 {{ activeCount }} 人在岗、{{ invitedCount }} 人待接受邀请</p>
      </div>
      <el-button v-if="perm.hasPerm('team:member:invite')" type="primary">邀请成员</el-button>
    </header>

    <section class="toolbar">
      <el-input v-model="keyword" placeholder="搜索姓名或邮箱" clearable class="search" />
      <el-select v-model="roleFilter" placeholder="团队角色" clearable class="role-select">
        <el-option label="组长 / 所有者" value="OWNER" />
        <el-option label="团队管理员" value="ADMIN" />
        <el-option label="团队成员" value="MEMBER" />
        <el-option label="观察员" value="VIEWER" />
      </el-select>
      <span class="count">{{ filtered.length }} 人</span>
    </section>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-table
      v-loading="loading"
      :data="filtered"
      row-key="id"
      class="table"
      empty-text="没有符合条件的成员"
    >
      <el-table-column label="成员" min-width="210">
        <template #default="{ row }">
          <div class="member-cell">
            <span class="avatar">{{ row.userName?.slice(0, 1) }}</span>
            <div>
              <strong>{{ row.userName }}</strong>
              <span class="email">{{ row.email }}</span>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="dept" label="部门 / 职能" min-width="150" show-overflow-tooltip />
      <el-table-column label="团队角色" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="roleMeta(row.teamRole).type" effect="plain">
            {{ roleMeta(row.teamRole).label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="席位" width="96">
        <template #default="{ row }">
          <span class="seat" :class="row.seatStatus?.toLowerCase()">
            {{ row.seatStatus === 'ACTIVE' ? '已占用' : row.seatStatus === 'INVITED' ? '待接受' : row.seatStatus }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="项目角色" width="110">
        <template #default="{ row }">
          <span class="mono">{{ row.projectCount || 0 }} 个项目</span>
        </template>
      </el-table-column>
      <el-table-column label="加入时间" width="160">
        <template #default="{ row }">
          <span class="mono">{{ (row.joinedAt || '').slice(0, 10) }}</span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { teamApi } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 成员与席位：团队域数据，按 tenantId 查询。
 * 角色与席位状态分开显示——角色决定"能做什么"，席位决定"占不占名额"。
 */
interface MemberRow {
  id: string
  userName: string
  email?: string
  dept?: string
  teamRole: string
  seatStatus?: string
  projectCount?: number
  joinedAt?: string
}

const userStore = useUserStore()
const perm = usePermissionStore()
const loading = ref(true)
const error = ref('')
const members = ref<MemberRow[]>([])
const keyword = ref('')
const roleFilter = ref('')

const activeCount = computed(() => members.value.filter((m) => m.seatStatus === 'ACTIVE').length)
const invitedCount = computed(() => members.value.filter((m) => m.seatStatus === 'INVITED').length)

const filtered = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  return members.value.filter((m) => {
    const matchRole = !roleFilter.value || m.teamRole === roleFilter.value
    const matchText =
      !text ||
      m.userName.toLowerCase().includes(text) ||
      (m.email || '').toLowerCase().includes(text)
    return matchRole && matchText
  })
})

const ROLE_META: Record<string, { label: string; type: 'success' | 'warning' | 'info' | 'danger' }> = {
  OWNER: { label: '组长', type: 'danger' },
  ADMIN: { label: '管理员', type: 'warning' },
  MEMBER: { label: '成员', type: 'success' },
  VIEWER: { label: '观察员', type: 'info' }
}

function roleMeta(role: string) {
  return ROLE_META[role] || { label: role, type: 'info' as const }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const tenantId = userStore.currentTenantId
    if (!tenantId) {
      error.value = '当前没有选中团队'
      return
    }
    members.value = ((await teamApi.members(tenantId)) as MemberRow[]) || []
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '成员列表加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.member-list {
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
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.search {
  max-width: 240px;
}
.role-select {
  width: 150px;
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
.member-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.avatar {
  width: 30px;
  height: 30px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: #eef2f7;
  color: var(--tc-text-secondary);
  font-size: 13px;
  font-weight: 600;
}
.member-cell strong {
  display: block;
  font-size: 13px;
  font-weight: 500;
}
.email {
  color: var(--tc-text-muted);
  font-size: 10px;
}
.seat {
  font-size: 12px;
}
.seat.active {
  color: var(--tc-success);
}
.seat.invited {
  color: var(--tc-warning);
}
.mono {
  color: var(--tc-text-secondary);
  font-size: 11px;
}
</style>
