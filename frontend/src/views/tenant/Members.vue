<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>成员管理</h2>
        <p>维护团队成员、角色与所属部门岗位</p>
      </div>
      <div class="flex-center">
        <el-button @click="openInvite">生成邀请码</el-button>
        <el-button type="primary" @click="openCreate">新增成员</el-button>
      </div>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 14px">
        <div class="flex-center">
          <el-input v-model="keyword" placeholder="搜索成员姓名 / 用户名" clearable style="width: 240px" />
          <el-select v-model="departmentFilter" placeholder="按部门筛选" clearable style="width: 160px">
            <el-option v-for="dept in departments" :key="dept.id" :label="dept.name" :value="dept.id" />
          </el-select>
        </div>
        <span class="tiny muted">共 {{ filtered.length }} 名成员</span>
      </div>
      <el-table v-loading="loading" :data="filtered" style="width: 100%">
        <el-table-column label="成员" min-width="170">
          <template #default="{ row }">
            <div class="flex-center">
              <el-avatar :size="30" class="avatar">{{ (row.nickname || '?').slice(0, 1) }}</el-avatar>
              <div>
                <div class="member-name">{{ row.nickname }}</div>
                <div class="tiny muted">{{ row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110">
          <template #default="{ row }">
            <el-tag :type="row.role === 'OWNER' ? 'warning' : row.role === 'ADMIN' ? 'primary' : 'info'" effect="plain" size="small">
              {{ roleLabel(row.role) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="departmentName" label="部门" width="130">
          <template #default="{ row }">{{ row.departmentName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="positionName" label="岗位" width="140">
          <template #default="{ row }">{{ row.positionName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small">
              {{ row.status === 1 ? '正常' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="加入时间" width="170" />
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 1 && row.role !== 'OWNER'" link type="danger" @click="disable(row)">停用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑成员' : '新增成员'" width="560px">
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="用户名" :required="!form.id">
            <el-input v-model="form.username" :disabled="!!form.id" placeholder="登录用户名" />
          </el-form-item>
          <el-form-item label="姓名">
            <el-input v-model="form.nickname" placeholder="用于任务与群聊展示" />
          </el-form-item>
          <el-form-item label="角色">
            <el-select v-model="form.role" style="width: 100%">
              <el-option label="管理员" value="ADMIN" />
              <el-option label="成员" value="MEMBER" />
              <el-option v-if="form.id" label="所有者" value="OWNER" />
            </el-select>
          </el-form-item>
          <el-form-item label="部门">
            <el-select v-model="form.departmentId" clearable style="width: 100%">
              <el-option v-for="dept in departments" :key="dept.id" :label="dept.name" :value="dept.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="岗位">
            <el-select v-model="form.positionId" clearable style="width: 100%">
              <el-option v-for="pos in positions" :key="pos.id" :label="pos.name" :value="pos.id" />
            </el-select>
          </el-form-item>
          <el-form-item :label="form.id ? '重置密码' : '初始密码'" :required="!form.id">
            <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" />
          </el-form-item>
        </div>
        <el-form-item v-if="form.id" label="账号状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="inviteDialog" title="成员邀请码" width="560px">
      <div class="stack">
        <div v-if="createdInvite" class="invite-result">
          <div class="tiny muted">邀请码</div>
          <div class="invite-code">{{ createdInvite.code }}</div>
          <div class="tiny muted">有效期至 {{ createdInvite.expiresAt }}，新成员可在注册页输入邀请码加入</div>
        </div>
        <el-form :model="inviteForm" label-width="90px" inline>
          <el-form-item label="角色">
            <el-select v-model="inviteForm.role" style="width: 110px">
              <el-option label="管理员" value="ADMIN" />
              <el-option label="成员" value="MEMBER" />
            </el-select>
          </el-form-item>
          <el-form-item label="部门">
            <el-select v-model="inviteForm.departmentId" clearable style="width: 130px">
              <el-option v-for="dept in departments" :key="dept.id" :label="dept.name" :value="dept.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="有效天数">
            <el-input-number v-model="inviteForm.expiresInDays" :min="1" :max="30" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="inviting" @click="createInvite">生成</el-button>
          </el-form-item>
        </el-form>
        <el-divider content-position="left">历史邀请码</el-divider>
        <el-table :data="invites" size="small" style="width: 100%">
          <el-table-column prop="code" label="邀请码" width="110" />
          <el-table-column label="角色" width="90">
            <template #default="{ row }">{{ roleLabel(row.role) }}</template>
          </el-table-column>
          <el-table-column prop="expiresAt" label="有效期至" width="170" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.usedBy ? 'info' : isExpired(row) ? 'danger' : 'success'" size="small" effect="light">
                {{ row.usedBy ? '已使用' : isExpired(row) ? '已过期' : '可用' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="inviteDialog = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'

const members = ref<any[]>([])
const departments = ref<any[]>([])
const positions = ref<any[]>([])
const invites = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const inviting = ref(false)
const dialog = ref(false)
const inviteDialog = ref(false)
const createdInvite = ref<any>(null)
const keyword = ref('')
const departmentFilter = ref<number | null>(null)
const form = reactive<any>({})
const inviteForm = reactive<any>({ role: 'MEMBER', departmentId: null, expiresInDays: 7 })

const roleLabel = (role: string) => ({ OWNER: '所有者', ADMIN: '管理员', MEMBER: '成员' }[role] || role || '成员')
const isExpired = (row: any) => dayjs(row.expiresAt).isBefore(dayjs())

const filtered = computed(() =>
  members.value.filter((m) => {
    const matchKeyword = !keyword.value || m.nickname?.includes(keyword.value) || m.username?.includes(keyword.value)
    const matchDept = !departmentFilter.value || m.departmentId === departmentFilter.value
    return matchKeyword && matchDept
  })
)

const load = async () => {
  loading.value = true
  try {
    members.value = await tenantApi.members()
  } finally {
    loading.value = false
  }
}

const loadRefs = async () => {
  const [deptData, posData] = await Promise.all([tenantApi.departments(), tenantApi.positions()])
  departments.value = deptData
  positions.value = posData
}

const openCreate = () => {
  Object.assign(form, {
    id: null,
    username: '',
    nickname: '',
    password: '123456',
    role: 'MEMBER',
    departmentId: null,
    positionId: null,
    status: 1
  })
  dialog.value = true
}

const openEdit = (row: any) => {
  Object.assign(form, {
    id: row.id,
    username: row.username,
    nickname: row.nickname,
    password: '',
    role: row.role,
    departmentId: row.departmentId,
    positionId: row.positionId,
    status: row.status
  })
  dialog.value = true
}

const save = async () => {
  if (!form.id) {
    if (!form.username.trim() || !form.password) {
      ElMessage.warning('请填写用户名与初始密码')
      return
    }
  }
  saving.value = true
  try {
    if (form.id) {
      const payload: any = { ...form }
      delete payload.username
      if (!payload.password) delete payload.password
      await tenantApi.updateMember(form.id, payload)
    } else {
      await tenantApi.createMember(form)
    }
    ElMessage.success('成员信息已保存')
    dialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

const disable = async (row: any) => {
  await ElMessageBox.confirm(`确定停用成员「${row.nickname}」吗？`, '停用成员', { type: 'warning' })
  await tenantApi.disableMember(row.id)
  ElMessage.success('已停用')
  await load()
}

const openInvite = async () => {
  createdInvite.value = null
  inviteDialog.value = true
  invites.value = await tenantApi.invites()
}

const createInvite = async () => {
  inviting.value = true
  try {
    createdInvite.value = await tenantApi.inviteMember(inviteForm)
    invites.value = await tenantApi.invites()
    ElMessage.success('邀请码已生成')
  } finally {
    inviting.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadRefs()])
})
</script>

<style scoped>
.avatar {
  background: linear-gradient(135deg, #93c5fd, #3b82f6);
  font-weight: 700;
}
.member-name {
  font-size: 13px;
  font-weight: 600;
}
.invite-result {
  background: #edf3ff;
  border: 1px dashed #b8cdf7;
  border-radius: 12px;
  padding: 14px;
  text-align: center;
}
.invite-code {
  font-size: 28px;
  font-weight: 800;
  letter-spacing: 0.16em;
  color: #1d4ed8;
  margin: 6px 0;
}
</style>
