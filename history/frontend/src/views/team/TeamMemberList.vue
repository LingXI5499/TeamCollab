<template>
  <div class="member-list">
    <header class="head">
      <div>
        <p class="eyebrow">TEAM / MEMBERS</p>
        <h1>团队成员</h1>
        <p class="sub">
          组长 / 所有者 {{ roleCount('OWNER') }} 人（唯一），团队成员 {{ roleCount('MEMBER') }} 人
          <span class="sep">·</span>席位 {{ team?.seatUsed ?? '—' }} / {{ team?.seatLimit ?? '—' }}
          <span class="sep">·</span>待接受邀请 {{ pendingInviteCount }}
        </p>
      </div>
      <div class="head-actions">
        <el-button v-if="pendingInviteCount > 0" @click="inviteListVisible = true">
          待接受邀请 {{ pendingInviteCount }}
        </el-button>
        <el-button v-if="canInvite" type="primary" @click="openInvite">邀请成员</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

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
          <span v-if="['OWNER', 'TENANT_OWNER'].includes(row.teamRole)" class="lock">唯一</span>
        </template>
      </el-table-column>
      <el-table-column label="项目数" width="82" align="center" prop="projectCount" />
      <el-table-column label="席位" width="92">
        <template #default="{ row }">
          <span class="seat" :class="row.seatStatus?.toLowerCase()">
            {{ row.seatStatus === 'ACTIVE' ? '已占用' : row.seatStatus === 'INVITED' ? '待接受' : row.seatStatus === 'DISABLED' ? '已停用' : row.seatStatus }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="加入时间" width="120">
        <template #default="{ row }">
          <span class="mono">{{ (row.joinedAt || '').slice(0, 10) }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="canRemove" label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <template v-if="row.teamRole !== 'OWNER'">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.seatStatus === 'DISABLED' ? 'success' : 'warning'" @click="toggleStatus(row)">
              {{ row.seatStatus === 'DISABLED' ? '启用' : '停用' }}
            </el-button>
            <el-button link type="danger" @click="remove(row)">移除</el-button>
          </template>
          <span v-else class="mono">不可操作</span>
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

    <!-- 编辑成员：只改姓名、手机号、部门，邮箱和身份不在这里改 -->
    <el-dialog v-model="editVisible" title="编辑成员" width="460px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="姓名">
          <el-input v-model="editForm.userName" maxlength="64" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="editForm.phone" maxlength="32" placeholder="可选" />
        </el-form-item>
        <el-form-item label="部门">
          <el-input v-model="editForm.dept" maxlength="64" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 待接受邀请：取消后邀请链接立即失效 -->
    <el-dialog v-model="inviteListVisible" title="待接受邀请" width="560px">
      <el-table :data="invitations" size="small" empty-text="没有待接受邀请">
        <el-table-column prop="email" label="邮箱" min-width="200" />
        <el-table-column prop="userName" label="姓名" width="100" />
        <el-table-column label="过期时间" width="150">
          <template #default="{ row }">{{ String(row.expireTime || '').replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="danger" @click="cancelInvite(row)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 邀请成员：生成邀请链接，对方登录后接受 -->
    <el-dialog v-model="inviteDialog" title="邀请成员" width="480px">
      <el-form ref="inviteFormRef" :model="inviteForm" :rules="inviteRules" label-width="86px">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="inviteForm.name" placeholder="对方怎么称呼" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="inviteForm.email" placeholder="用于接收邀请和登录" />
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        title="邀请进来统一是团队成员；组长身份唯一，只能通过转让获得"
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
 * 团队成员：团队域数据，按 tenantId 查询。
 *
 * 口径已收敛：团队只保留 OWNER / MEMBER 两种身份，不再有 ADMIN / VIEWER；
 * 项目内角色不在这里展示，避免把“团队身份”和“项目权限”混在一张表里。
 */
interface MemberRow {
  id: string
  userName: string
  email?: string
  phone?: string
  dept?: string
  teamRole: string
  seatStatus?: string
  projectCount?: number
  joinedAt?: string
}

interface TeamDetail {
  id: string
  tenantName: string
  seatLimit?: number
  seatUsed?: number
  ownerName?: string
}

interface InvitationRow {
  inviteId: string
  email: string
  userName?: string
  teamRole: string
  status: string
  expireTime?: string
  inviteUrl?: string
}

const userStore = useUserStore()
const perm = usePermissionStore()
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const members = ref<MemberRow[]>([])
const invitations = ref<InvitationRow[]>([])
const team = ref<TeamDetail | null>(null)
const keyword = ref('')
const roleFilter = ref('')
const page = ref(1)
const pageSize = ref(8)

const canInvite = computed(() => perm.hasPerm('team:member:invite'))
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
      // 组长固定第一，待接受邀请沉底，其余按姓名排序
      const roleWeight: Record<string, number> = { OWNER: 0, MEMBER: 1 }
      const roleDiff = (roleWeight[a.teamRole] ?? 2) - (roleWeight[b.teamRole] ?? 2)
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

const ROLE_META: Record<string, { label: string; type: 'primary' | 'success' | 'warning' | 'info' | 'danger' }> = {
  OWNER: { label: '组长 / 所有者', type: 'primary' },
  MEMBER: { label: '团队成员', type: 'success' }
}

function roleMeta(role: string) {
  return ROLE_META[role] || { label: role, type: 'info' as const }
}

function roleCount(role: string) {
  return members.value.filter((m) => m.teamRole === role).length
}

const pendingInviteCount = computed(
  () => invitations.value.filter((invite) => invite.status === 'PENDING').length
)

const roleOptions = computed(() => [
  { value: '', label: '全部', count: members.value.length },
  { value: 'OWNER', label: '组长', count: roleCount('OWNER') },
  { value: 'MEMBER', label: '成员', count: roleCount('MEMBER') }
])

// ---------- 邀请 ----------
const inviteDialog = ref(false)
const inviteListVisible = ref(false)
const inviteResultDialog = ref(false)
const inviteFormRef = ref<FormInstance>()
const inviteResult = ref<Record<string, unknown> | null>(null)
const inviteForm = reactive({
  name: '',
  email: '',
  teamRole: 'MEMBER' as const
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
    await load()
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

async function cancelInvite(row: InvitationRow) {
  try {
    await ElMessageBox.confirm(`取消后「${row.email}」的邀请链接立即失效，确认取消？`, '取消邀请', {
      type: 'warning',
      confirmButtonText: '取消邀请'
    })
  } catch {
    return
  }
  try {
    await teamApi.cancelInvitation(userStore.currentTenantId, row.inviteId)
    ElMessage.success('邀请已取消')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '取消失败')
  }
}

// ---------- 编辑成员 ----------
const editVisible = ref(false)
const editMember = ref<MemberRow | null>(null)
const editForm = reactive({ userName: '', phone: '', dept: '' })

function openEdit(row: MemberRow) {
  editMember.value = row
  editForm.userName = row.userName || ''
  editForm.phone = (row as MemberRow & { phone?: string }).phone || ''
  editForm.dept = row.dept || ''
  editVisible.value = true
}

async function saveEdit() {
  if (!editMember.value || !editForm.userName.trim()) {
    ElMessage.warning('成员姓名不能为空')
    return
  }
  saving.value = true
  try {
    await teamApi.updateMember(userStore.currentTenantId, editMember.value.id, {
      userName: editForm.userName.trim(),
      phone: editForm.phone.trim(),
      dept: editForm.dept.trim()
    })
    ElMessage.success('成员资料已更新')
    editVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: MemberRow) {
  const target = row.seatStatus === 'DISABLED' ? 'ACTIVE' : 'DISABLED'
  try {
    await ElMessageBox.confirm(
      target === 'DISABLED'
        ? `停用后「${row.userName}」将无法登录团队，席位会被释放。确认停用？`
        : `启用后「${row.userName}」可以重新登录团队，并占用一个席位。确认启用？`,
      target === 'DISABLED' ? '停用成员' : '启用成员',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await teamApi.updateMemberStatus(userStore.currentTenantId, row.id, target)
    ElMessage.success(target === 'DISABLED' ? '成员已停用' : '成员已启用')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '操作失败')
  }
}

// ---------- 移除成员 ----------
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

async function load() {
  loading.value = true
  error.value = ''
  try {
    const tenantId = userStore.currentTenantId
    if (!tenantId) {
      error.value = '当前没有选中团队'
      return
    }
    const [memberList, teamDetail, inviteList] = await Promise.all([
      teamApi.members(tenantId),
      teamApi.detail(tenantId).catch(() => null),
      teamApi.invitations(tenantId).catch(() => [])
    ])
    members.value = (memberList as MemberRow[]) || []
    invitations.value = (inviteList as InvitationRow[]) || []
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
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  display: none;
}
.head h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.2;
}
.sub {
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}
.head-actions {
  display: flex;
  gap: 8px;
}
.sub .sep {
  margin: 0 7px;
  color: var(--tc-border-strong);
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
.seat.disabled {
  color: var(--tc-danger);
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
