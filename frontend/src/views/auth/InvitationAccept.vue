<template>
  <div class="invite-page">
    <section class="invite-card">
      <header class="brand">
        <span class="logo">T</span>
        <div>
          <h1>TeamCollab</h1>
          <p>团队邀请</p>
        </div>
      </header>

      <div v-if="loading" class="state">
        <el-skeleton :rows="4" animated />
      </div>

      <el-result
        v-else-if="error"
        icon="warning"
        title="邀请不可用"
        :sub-title="error"
      >
        <template #extra>
          <el-button @click="load">重新加载</el-button>
          <el-button type="primary" @click="router.replace('/login')">去登录</el-button>
        </template>
      </el-result>

      <template v-else-if="preview">
        <div class="invite-head">
          <el-tag size="small" effect="plain">邀请加入</el-tag>
          <h2>{{ preview.tenantName }}</h2>
          <p>邀请你以「{{ roleLabel }}」身份加入团队。</p>
        </div>

        <el-descriptions :column="1" border size="small" class="invite-meta">
          <el-descriptions-item label="邀请邮箱">{{ preview.email || '未指定' }}</el-descriptions-item>
          <el-descriptions-item label="团队身份">{{ roleLabel }}</el-descriptions-item>
          <el-descriptions-item label="有效期至">
            {{ preview.expireTime ? preview.expireTime.replace('T', ' ').slice(0, 16) : '长期有效' }}
          </el-descriptions-item>
        </el-descriptions>

        <el-alert
          v-if="!preview.valid"
          class="notice"
          type="warning"
          show-icon
          :closable="false"
          title="邀请已失效"
          :description="preview.status === 'EXPIRED' ? '邀请已过期，请联系团队管理员重发。' : '邀请已被接受或取消，不能再使用。'"
        />

        <template v-else>
          <el-alert
            v-if="loggedMismatch"
            class="notice"
            type="warning"
            show-icon
            :closable="false"
            title="当前登录账号与邀请邮箱不一致"
            :description="`请先退出当前账号，再用 ${preview.email} 登录后接受邀请。`"
          >
            <template #default>
              <el-button size="small" @click="switchAccount">退出并切换账号</el-button>
            </template>
          </el-alert>

          <el-alert
            v-else-if="needLogin"
            class="notice"
            type="info"
            show-icon
            :closable="false"
            title="该邮箱已有账号"
            description="为保证账号安全，请先登录，再回到本页接受邀请。"
          >
            <template #default>
              <el-button type="primary" size="small" @click="goLogin">去登录</el-button>
            </template>
          </el-alert>

          <el-form
            v-else-if="!preview.accountExists"
            ref="formRef"
            :model="form"
            :rules="rules"
            label-position="top"
            class="invite-form"
          >
            <el-form-item label="姓名" prop="realName">
              <el-input v-model="form.realName" maxlength="64" placeholder="请输入真实姓名" />
            </el-form-item>
            <el-form-item label="设置密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                show-password
                autocomplete="new-password"
                placeholder="8-64 位，需同时包含字母和数字"
              />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input
                v-model="form.confirmPassword"
                type="password"
                show-password
                autocomplete="new-password"
                placeholder="请再次输入密码"
              />
            </el-form-item>
          </el-form>

          <div v-if="!needLogin && !loggedMismatch" class="actions">
            <el-button
              type="primary"
              size="large"
              :loading="submitting"
              @click="accept"
            >
              {{ preview.accountExists ? '接受邀请' : '接受并创建账号' }}
            </el-button>
            <el-button size="large" @click="router.replace('/login')">取消</el-button>
          </div>
        </template>
      </template>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { invitationApi, type InvitationPreview } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

/**
 * 邀请接受页：公开链接入口。
 * - 邮箱未注册：填写姓名和密码，接受邀请即开户并登录
 * - 邮箱已注册：先登录，再回到本页一键接受，不能在链接里重置密码
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const token = String(route.params.token || '')

const loading = ref(true)
const error = ref('')
const preview = ref<InvitationPreview | null>(null)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({ realName: '', password: '', confirmPassword: '' })

const roleLabel = computed(() => {
  const role = preview.value?.teamRole
  if (role === 'OWNER') return '团队 BOSS'
  return '团队成员'
})

const loggedMismatch = computed(() => {
  if (!userStore.isLoggedIn || !preview.value?.email) return false
  const current = (userStore.user?.email || '').toLowerCase()
  return current !== preview.value.email.toLowerCase()
})

const needLogin = computed(() =>
  !!preview.value?.accountExists && !userStore.isLoggedIn
)

const rules: FormRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [
    { required: true, message: '请设置密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码长度必须为 8-64 个字符', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/, message: '密码必须同时包含字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    if (userStore.isLoggedIn && !userStore.user) {
      await userStore.fetchProfile().catch(() => undefined)
    }
    preview.value = await invitationApi.preview(token)
    form.realName = preview.value.userName || ''
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '邀请加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function goLogin() {
  router.push({ path: '/login', query: { redirect: `/invite/${token}` } })
}

async function switchAccount() {
  await userStore.logout()
  goLogin()
}

async function accept() {
  if (!preview.value || submitting.value) return
  let password = ''
  if (!preview.value.accountExists) {
    const valid = await formRef.value?.validate().catch(() => false)
    if (!valid) return
    password = form.password
  }

  submitting.value = true
  try {
    await invitationApi.accept(token, preview.value.accountExists
      ? {}
      : { realName: form.realName.trim(), password })
    // 新账号接受后直接登录，避免用户再手输一次刚设置的密码
    if (!userStore.isLoggedIn) {
      await userStore.login({
        account: preview.value.email || '',
        password,
        principalType: 'TENANT_MEMBER'
      })
    } else {
      await userStore.fetchTeams()
    }
    ElMessage.success(`已加入「${preview.value.tenantName}」`)
    await router.replace('/workbench')
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '接受邀请失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.invite-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 32px 16px;
  background: var(--tc-bg);
}

.invite-card {
  width: 460px;
  max-width: 100%;
  padding: 28px 30px 30px;
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  background: var(--tc-surface);
  box-shadow: 0 24px 60px -36px rgba(16, 24, 40, 0.26);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
}

.logo {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: var(--tc-primary);
  color: #ffffff;
  font-weight: 700;
}

.brand h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 17px;
  font-weight: 600;
}

.brand p {
  margin: 2px 0 0;
  color: var(--tc-text-muted);
  font-size: 12px;
}

.invite-head h2 {
  margin: 10px 0 0;
  color: var(--tc-text);
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.invite-head p {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}

.invite-meta {
  margin-top: 20px;
}

.notice {
  margin-top: 16px;
}

.invite-form {
  margin-top: 18px;
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 24px;
}

.actions .el-button {
  flex: 1;
}

.state {
  padding: 8px 0;
}

@media (max-width: 520px) {
  .invite-card {
    padding: 24px 20px;
  }
}
</style>
