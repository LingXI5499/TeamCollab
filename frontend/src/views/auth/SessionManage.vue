<template>
  <div class="session-page">
    <header class="page-head">
      <div>
        <h1>登录设备</h1>
        <p>查看当前账号的登录会话，可单独下线陌生设备；改密后其他设备会自动退出。</p>
      </div>
      <el-button :loading="loading" @click="loadSessions">刷新</el-button>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" class="error-bar">
      <template #default>
        <el-button type="primary" link @click="loadSessions">重试</el-button>
      </template>
    </el-alert>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="sessions" empty-text="暂无登录设备" row-key="sessionId">
        <el-table-column label="设备" min-width="150">
          <template #default="{ row }">
            <span>{{ row.device || '未知设备' }}</span>
            <el-tag v-if="row.current" size="small" type="success" effect="plain" class="current-tag">当前</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP 地址" min-width="130" />
        <el-table-column prop="userAgent" label="客户端" min-width="240" show-overflow-tooltip />
        <el-table-column label="最近活跃" min-width="170">
          <template #default="{ row }">{{ formatTime(row.lastActiveAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="danger"
              :loading="revoking === row.sessionId"
              @click="revoke(row)"
            >
              {{ row.current ? '退出登录' : '下线' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="password-card">
      <template #header>
        <div class="card-head">
          <span>修改密码</span>
          <span class="card-hint">修改成功后，除当前设备外的会话都会失效</span>
        </div>
      </template>

      <el-form
        ref="passwordFormRef"
        :model="passwordForm"
        :rules="passwordRules"
        label-width="92px"
        class="password-form"
      >
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="passwordForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="passwordForm.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="passwordForm.confirmPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="changingPassword" @click="submitPassword">保存新密码</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { authApi } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

// 后端返回的会话结构，字段与 SessionVO 对齐
interface SessionRow {
  sessionId: string
  device?: string
  ip?: string
  userAgent?: string
  lastActiveAt?: string
  current?: boolean
}

const router = useRouter()
const userStore = useUserStore()

const sessions = ref<SessionRow[]>([])
const loading = ref(false)
const error = ref('')
const revoking = ref('')

const passwordFormRef = ref<FormInstance>()
const changingPassword = ref(false)
const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, message: '新密码至少 8 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入的密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

async function loadSessions() {
  loading.value = true
  error.value = ''
  try {
    const data = await authApi.sessions()
    sessions.value = data as unknown as SessionRow[]
  } catch (e) {
    sessions.value = []
    error.value = e instanceof HttpError ? e.message : '加载登录设备失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function revoke(row: SessionRow) {
  const message = row.current
    ? '退出后当前设备需要重新登录，确定继续？'
    : '下线后该设备需要重新登录，确定继续？'
  try {
    await ElMessageBox.confirm(message, row.current ? '退出登录' : '下线设备', {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
  } catch {
    // 用户取消
    return
  }

  revoking.value = row.sessionId
  try {
    await authApi.revokeSession(row.sessionId)
    if (row.current) {
      userStore.reset()
      ElMessage.success('已退出登录')
      router.replace({ name: 'Login' })
      return
    }
    ElMessage.success('该设备已下线')
    await loadSessions()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '下线失败，请稍后重试')
  } finally {
    revoking.value = ''
  }
}

async function submitPassword() {
  const valid = await passwordFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  changingPassword.value = true
  try {
    await authApi.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码已更新，其他设备已退出')
    passwordFormRef.value?.resetFields()
    await loadSessions()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '修改密码失败，请稍后重试')
  } finally {
    changingPassword.value = false
  }
}

function formatTime(value?: string) {
  if (!value) {
    return '—'
  }
  return value.replace('T', ' ').slice(0, 19)
}

onMounted(loadSessions)
</script>

<style scoped>
.session-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  color: var(--tc-text);
}

.page-head p {
  margin: 7px 0 0;
  font-size: 13px;
  color: var(--tc-text-secondary);
}

.error-bar {
  margin-bottom: 4px;
}

.current-tag {
  margin-left: 8px;
}

.password-card {
  max-width: 640px;
}

.card-head {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.card-hint {
  font-size: 12px;
  color: var(--tc-text-muted);
  font-weight: normal;
}

.password-form {
  margin-top: 8px;
}
</style>
