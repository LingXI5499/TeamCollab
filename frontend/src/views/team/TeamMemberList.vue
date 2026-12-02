<template>
  <div class="member-list">
    <header class="head">
      <div>
        <p class="eyebrow">TEAM / MEMBERS</p>
        <h1>成员与席位</h1>
        <p class="sub">
          团队级身份只有 3 种：组长 / 所有者 {{ roleCount('OWNER') }} 人（唯一）、团队管理员 {{ roleCount('ADMIN') }} 人、团队成员 {{ roleCount('MEMBER') }} 人；
          项目观察员只在具体项目内生效，不占团队身份。席位 {{ team?.seatUsed ?? '—' }} / {{ team?.seatLimit ?? '—' }}
        </p>
      </div>
      <div class="head-actions">
        <el-button @click="exportCsv">导出名单</el-button>
        <el-button v-if="canInvite" type="primary" @click="openInvite">邀请成员</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <section class="member-stats">
      <article class="stat">
        <span class="stat-label">已用席位</span>
        <strong>{{ team?.seatUsed ?? members.length }} / {{ team?.seatLimit ?? '—' }}</strong>
        <small>Business 版席位，邀请待接受也占用</small>
      </article>
      <article class="stat">
        <span class="stat-label">待接受邀请</span>
        <strong>{{ pendingInviteCount }}</strong>
        <small>{{ pendingInviteCount ? '可重发或撤回' : '当前没有待接受邀请' }}</small>
      </article>
      <article class="stat">
        <span class="stat-label">团队身份</span>
        <strong>3 类</strong>
        <small>组长 1 · 管理员 {{ roleCount('ADMIN') }} · 成员 {{ roleCount('MEMBER') }}</small>
      </article>
    </section>

    <section class="toolbar">
      <div class="role-chips">
        <button
          v-for="option in roleOptions"
          :key="option.value"
          type="button"
          class="chip"
          :class="{ active: roleFilter === option.value }"
          @click="roleFilter = option.value"
        >
          {{ option.label }} {{ option.count }}
        </button>
      </div>
      <el-input v-model="keyword" placeholder="搜索姓名 / 邮箱" clearable class="search" />
      <span class="count">{{ filtered.length }} 人</span>
    </section>

    <el-table
      v-loading="loading"
      :data="paged"
      row-key="id"
      class="table"
      empty-text="没有符合条件的成员"
    >
      <el-table-column label="成员" min-width="220">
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
      <el-table-column prop="dept" label="部门 / 职能" min-width="130" show-overflow-tooltip />
      <el-table-column label="团队身份" width="150">
        <template #default="{ row }">
          <el-tag size="small" :type="roleMeta(row.teamRole).type" effect="plain">
            {{ roleMeta(row.teamRole).label }}
          </el-tag>
          <span v-if="row.teamRole === 'OWNER'" class="lock">唯一</span>
        </template>
      </el-table-column>
      <el-table-column label="项目角色" min-width="190">
        <template #default="{ row }">
          <div v-if="row.roles?.length" class="role-tags">
            <el-tag
              v-for="code in uniqueRoles(row.roles)"
              :key="code"
              size="small"
              type="info"
              effect="plain"
            >
              {{ projectRoleLabel(code) }}
            </el-tag>
          </div>
          <span v-else class="mono">未加入项目</span>
        </template>
      </el-table-column>
      <el-table-column label="席位" width="92">
        <template #default="{ row }">
          <span class="seat" :class="row.seatStatus?.toLowerCase()">
            {{ row.seatStatus === 'ACTIVE' ? '已占用' : row.seatStatus === 'INVITED' ? '待接受' : row.seatStatus }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="projectCount" label="项目数" width="82" align="center" />
      <el-table-column label="加入时间" width="120">
        <template #default="{ row }">
          <span class="mono">{{ (row.joinedAt || '').slice(0, 10) }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="canAssign || canRemove" label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="canAssign && row.teamRole !== 'OWNER'"
            link
            type="primary"
            @click="openRole(row)"
          >
            改身份
          </el-button>
          <el-button
            v-if="canRemove && row.teamRole !== 'OWNER'"
            link
            type="danger"
            @click="remove(row)"
          >
            移除
          </el-button>
          <span v-if="row.teamRole === 'OWNER'" class="mono">不可变更</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        :page-sizes="[8, 12, 20]"
        :total="filtered.length"
        layout="total, sizes, prev, pager, next"
        background
      />
    </div>

    <!-- 邀请成员：生成邀请链接，对方登录后接受 -->
    <el-dialog v-model="inviteDialog" title="邀请成员" width="480px">
      <el-form ref="inviteFormRef" :model="inviteForm" :rules="inviteRules" label-width="86px">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="inviteForm.name" placeholder="对方怎么称呼" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="inviteForm.email" placeholder="用于接收邀请和登录" />
        </el-form-item>
        <el-form-item label="团队身份" prop="teamRole">
          <el-radio-group v-model="inviteForm.teamRole">
            <el-radio value="ADMIN">团队管理员</el-radio>
            <el-radio value="MEMBER">团队成员</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        title="组长身份唯一，只能通过转让获得；观察员请在具体项目里授予"
      />
      <template #footer>
        <el-button @click="inviteDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitInvite">生成邀请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="inviteResultDialog" title="邀请已生成" width="520px">
      <p class="invite-result">把下面的链接发给对方，7 天内有效：</p>
      <div class="invite-link">
        <code>{{ inviteUrl }}</code>
        <el-button size="small" @click="copyInvite">复制</el-button>
      </div>
      <el-descriptions :column="1" border size="small" class="invite-meta">
        <el-descriptions-item label="姓名">{{ inviteResult?.email || inviteForm.name }}</el-descriptions-item>
        <el-descriptions-item label="团队身份">{{ roleMeta(String(inviteResult?.teamRole || inviteForm.teamRole)).label }}</el-descriptions-item>
        <el-descriptions-item label="过期时间">{{ String(inviteResult?.expireTime || '').replace('T', ' ').slice(0, 16) }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button type="primary" @click="inviteResultDialog = false">完成</el-button>
      </template>
    </el-dialog>

    <!-- 修改团队身份：只允许 ADMIN / MEMBER -->
    <el-dialog v-model="roleDialog" title="修改团队身份" width="420px">
      <p class="dialog-line">成员：<b>{{ activeMember?.userName }}</b></p>
      <el-radio-group v-model="targetRole">
        <el-radio value="ADMIN">团队管理员</el-radio>
        <el-radio value="MEMBER">团队成员</el-radio>
      </el-radio-group>
      <el-alert
        class="dialog-tip"
        type="warning"
        :closable="false"
        title="团队身份决定团队级权限；项目内角色请到项目角色页单独配置"
      />
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRole">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { teamApi } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 成员与席位：团队域数据，按 tenantId 查询。
 *
 * 口径（V1.3）：团队身份只允许 OWNER / ADMIN / MEMBER 三种；
 * PROJECT_LEAD / PROJECT_MEMBER / PROJECT_VIEWER 是项目角色，显示在“项目角色”列。
 * 分页在前端做（团队上限 200 人），避免为 10 来个人加一套后端分页参数。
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
  roles?: string[]
}

interface TeamDetail {
  id: string
  tenantName: string
  seatLimit?: number
  seatUsed?: number
  ownerName?: string
}

const userStore = useUserStore()
const perm = usePermissionStore()
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const members = ref<MemberRow[]>([])
const team = ref<TeamDetail | null>(null)
const keyword = ref('')
const roleFilter = ref('')
const page = ref(1)
const pageSize = ref(8)

const canInvite = computed(() => perm.hasPerm('team:member:invite'))
const canAssign = computed(() => perm.hasPerm('team:member:role:assign'))
const canRemove = computed(() => perm.hasPerm('team:member:remove'))

const filtered = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  return members.value
    .filter((m) => {
      const matchRole = !roleFilter.value || m.teamRole === roleFilter.value
      const matchText =
        !text ||
        m.userName.toLowerCase().includes(text) ||
        (m.email || '').toLowerCase().includes(text)
      return matchRole && matchText
    })
    .sort((a, b) => {
      // 组长、管理员、成员顺序固定；待接受邀请沉底，避免新邀请把负责人挤出首屏
      const roleWeight: Record<string, number> = { OWNER: 0, ADMIN: 1, MEMBER: 2 }
      const roleDiff = (roleWeight[a.teamRole] ?? 3) - (roleWeight[b.teamRole] ?? 3)
      if (roleDiff !== 0) return roleDiff
      const seatDiff = (a.seatStatus === 'INVITED' ? 1 : 0) - (b.seatStatus === 'INVITED' ? 1 : 0)
      if (seatDiff !== 0) return seatDiff
      return a.userName.localeCompare(b.userName, 'zh-CN')
    })
})

const paged = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})

// 搜索或筛角色后回到第一页，避免停在空页
watch([keyword, roleFilter], () => {
  page.value = 1
})

const ROLE_META: Record<string, { label: string; type: 'success' | 'warning' | 'info' | 'danger' }> = {
  OWNER: { label: '组长 / 所有者', type: 'danger' },
  ADMIN: { label: '团队管理员', type: 'warning' },
  MEMBER: { label: '团队成员', type: 'success' }
}

const PROJECT_ROLE_LABEL: Record<string, string> = {
  PROJECT_LEAD: '项目负责人',
  PROJECT_MEMBER: '项目成员',
  PROJECT_VIEWER: '项目观察员'
}

function roleMeta(role: string) {
  return ROLE_META[role] || { label: role, type: 'info' as const }
}

function projectRoleLabel(code: string) {
  return PROJECT_ROLE_LABEL[code] || code
}

function uniqueRoles(roles: string[]) {
  return Array.from(new Set(roles))
}

function roleCount(role: string) {
  return members.value.filter((m) => m.teamRole === role).length
}

const pendingInviteCount = computed(
  () => members.value.filter((m) => m.seatStatus === 'INVITED').length
)

const roleOptions = computed(() => [
  { value: '', label: '全部', count: members.value.length },
  { value: 'OWNER', label: '组长', count: roleCount('OWNER') },
  { value: 'ADMIN', label: '管理员', count: roleCount('ADMIN') },
  { value: 'MEMBER', label: '成员', count: roleCount('MEMBER') }
])

// ---------- 邀请 ----------
const inviteDialog = ref(false)
const inviteResultDialog = ref(false)
const inviteFormRef = ref<FormInstance>()
const inviteResult = ref<Record<string, unknown> | null>(null)
const inviteForm = reactive({
  name: '',
  email: '',
  teamRole: 'MEMBER' as 'ADMIN' | 'MEMBER'
})
const inviteRules: FormRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
  ]
}

const inviteUrl = computed(() => {
  const raw = String(inviteResult.value?.inviteUrl || '')
  if (!raw) return ''
  return raw.startsWith('http') ? raw : `${location.origin}${raw}`
})

function openInvite() {
  Object.assign(inviteForm, { name: '', email: '', teamRole: 'MEMBER' })
  inviteDialog.value = true
}

async function submitInvite() {
  const valid = await inviteFormRef.value?.validate().catch(() => false)
  if (!valid || !userStore.currentTenantId) return
  saving.value = true
  try {
    inviteResult.value = await teamApi.invite(userStore.currentTenantId, inviteForm)
    inviteDialog.value = false
    inviteResultDialog.value = true
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '生成邀请失败')
  } finally {
    saving.value = false
  }
}

async function copyInvite() {
  try {
    await navigator.clipboard.writeText(inviteUrl.value)
    ElMessage.success('邀请链接已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选中链接')
  }
}

// ---------- 改身份 / 移除 ----------
const roleDialog = ref(false)
const activeMember = ref<MemberRow | null>(null)
const targetRole = ref<'ADMIN' | 'MEMBER'>('MEMBER')

function openRole(row: MemberRow) {
  activeMember.value = row
  targetRole.value = row.teamRole === 'ADMIN' ? 'ADMIN' : 'MEMBER'
  roleDialog.value = true
}

async function saveRole() {
  if (!activeMember.value || !userStore.currentTenantId) return
  saving.value = true
  try {
    await teamApi.updateMemberRole(userStore.currentTenantId, activeMember.value.id, targetRole.value)
    ElMessage.success('团队身份已更新，权限已同步')
    roleDialog.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '修改身份失败')
  } finally {
    saving.value = false
  }
}

async function remove(row: MemberRow) {
  try {
    await ElMessageBox.confirm(
      `确定把「${row.userName}」移出团队？其项目角色会一并清空，席位随之释放。`,
      '移除成员',
      { type: 'warning', confirmButtonText: '移除' }
    )
  } catch {
    return
  }
  try {
    await teamApi.removeMember(userStore.currentTenantId, row.id)
    ElMessage.success('成员已移除')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '移除失败')
  }
}

function exportCsv() {
  const header = ['姓名', '邮箱', '部门', '团队身份', '席位', '项目数', '加入时间']
  const lines = filtered.value.map((m) => [
    m.userName,
    m.email || '',
    m.dept || '',
    roleMeta(m.teamRole).label,
    m.seatStatus || '',
    String(m.projectCount || 0),
    (m.joinedAt || '').slice(0, 10)
  ])
  const csv = [header, ...lines]
    .map((cols) => cols.map((value) => `"${String(value).replaceAll('"', '""')}"`).join(','))
    .join('\n')
  const blob = new Blob([`\ufeff${csv}`], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `团队成员-${new Date().toISOString().slice(0, 10)}.csv`
  link.click()
  URL.revokeObjectURL(url)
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
    const [memberList, teamDetail] = await Promise.all([
      teamApi.members(tenantId),
      teamApi.detail(tenantId).catch(() => null)
    ])
    members.value = (memberList as MemberRow[]) || []
    team.value = teamDetail as TeamDetail | null
    // 数据刷新后页码可能越界
    const maxPage = Math.max(1, Math.ceil(filtered.value.length / pageSize.value))
    if (page.value > maxPage) page.value = maxPage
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
.head-actions {
  display: flex;
  gap: 8px;
}
.member-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.stat {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 16px 18px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.stat-label {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.stat strong {
  color: var(--tc-text);
  font-size: 22px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.stat small {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.role-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
.chip {
  padding: 4px 10px;
  border: 1px solid var(--tc-border);
  border-radius: 999px;
  background: transparent;
  color: var(--tc-text-secondary);
  font-size: 11px;
  cursor: pointer;
}
.chip:hover {
  border-color: var(--tc-primary);
  color: var(--tc-primary);
}
.chip.active {
  border-color: var(--tc-primary);
  background: var(--tc-primary-soft);
  color: var(--tc-primary);
  font-weight: 500;
}
.search {
  width: 220px;
  margin-left: auto;
}
.count {
  flex: none;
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
  background: var(--tc-surface-2);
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
.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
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
.lock {
  margin-left: 4px;
  color: var(--tc-text-muted);
  font-size: 10px;
}
.mono {
  color: var(--tc-text-secondary);
  font-size: 11px;
}
.pager {
  display: flex;
  justify-content: flex-end;
}
.invite-result {
  margin: 0 0 8px;
  color: var(--tc-text-secondary);
  font-size: 13px;
}
.invite-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border: 1px solid var(--tc-border);
  border-radius: 6px;
  background: var(--tc-surface-2);
}
.invite-link code {
  flex: 1;
  overflow: hidden;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.invite-meta {
  margin-top: 14px;
}
.dialog-line {
  margin: 0 0 14px;
  font-size: 13px;
}
.dialog-tip {
  margin-top: 14px;
}
</style>
