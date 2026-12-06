<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>个人中心</h2>
        <p>查看账号信息、维护企业资料与修改密码</p>
      </div>
      <el-button type="danger" plain @click="logout">退出登录</el-button>
    </div>

    <div class="grid-2">
      <div class="card card-pad">
        <div class="card-title">我的账号</div>
        <div class="profile-head">
          <el-avatar :size="56" class="avatar">{{ (user.nickname || 'U').slice(0, 1) }}</el-avatar>
          <div>
            <div class="profile-name">{{ user.nickname || user.username }}</div>
            <div class="tiny muted">{{ user.username }} · {{ roleLabel(user.role) }}</div>
          </div>
        </div>
        <div class="detail-grid">
          <div class="detail-item"><span>租户编码</span><b>{{ user.tenantCode || '-' }}</b></div>
          <div class="detail-item"><span>企业名称</span><b>{{ user.tenantName || '-' }}</b></div>
          <div class="detail-item"><span>账号类型</span><b>{{ user.userType === 'TENANT' ? '租户成员' : '平台用户' }}</b></div>
          <div class="detail-item"><span>订阅到期</span><b>{{ user.subscriptionEndAt || '-' }}</b></div>
        </div>
        <div class="tiny muted" style="margin-top: 12px">账号由租户管理员统一创建，如忘记密码请联系管理员重置。</div>
      </div>

      <div class="card card-pad">
        <div class="card-title">修改密码</div>
        <el-form :model="pwdForm" label-width="90px">
          <el-form-item label="原密码">
            <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
          </el-form-item>
          <el-form-item label="新密码">
            <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 6 位" />
          </el-form-item>
          <el-form-item label="确认密码">
            <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="changePassword">保存新密码</el-button>
          </el-form-item>
        </el-form>
      </div>
    </div>

    <div v-if="auth.isAdmin" class="card card-pad">
      <div class="card-title">企业资料</div>
      <el-form :model="tenantForm" label-width="90px" style="max-width: 520px">
        <el-form-item label="企业名称">
          <el-input v-model="tenantForm.name" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="tenantForm.contactName" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="tenantSaving" @click="saveTenant">保存企业资料</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi, tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const user = ref<any>({ ...(auth.user || {}) })
const saving = ref(false)
const tenantSaving = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const tenantForm = reactive({ name: '', contactName: '' })

const roleLabel = (role: string) => ({ OWNER: '所有者', ADMIN: '管理员', MEMBER: '成员' }[role] || '成员')

const load = async () => {
  const data = await tenantApi.current()
  const tenant = data.tenant || {}
  Object.assign(tenantForm, { name: tenant.name || '', contactName: tenant.contactName || '' })
  user.value = { ...user.value, ...tenant }
}

const changePassword = async () => {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写原密码与新密码')
    return
  }
  if (pwdForm.newPassword.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  saving.value = true
  try {
    await authApi.changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码已修改，请重新登录')
    auth.logout()
  } finally {
    saving.value = false
  }
}

const saveTenant = async () => {
  if (!tenantForm.name.trim()) {
    ElMessage.warning('企业名称不能为空')
    return
  }
  tenantSaving.value = true
  try {
    await tenantApi.updateTenant(tenantForm)
    ElMessage.success('企业资料已更新')
    await load()
  } finally {
    tenantSaving.value = false
  }
}

const logout = () => auth.logout()

onMounted(load)
</script>

<style scoped>
.profile-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 16px;
}
.avatar {
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  font-weight: 700;
}
.profile-name {
  font-size: 18px;
  font-weight: 700;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.detail-item {
  background: #f8fafc;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--app-muted);
}
.detail-item b {
  color: #1e293b;
  font-size: 13px;
}
</style>
