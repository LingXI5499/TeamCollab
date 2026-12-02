<template>
  <div class="login">
    <div class="card">
      <div class="brand">
        <span class="logo">T</span>
        <div>
          <h1>TeamCollab</h1>
          <p>团队协作与交付管理</p>
        </div>
        <span class="environment">本地演示</span>
      </div>

      <div class="login-content">
        <DemoAccountGrid
          :loading-id="demoLoading"
          :disabled="loading || !!demoLoading"
          @select="loginDemo"
        />

        <section class="manual-panel" aria-label="账号密码登录">
          <div class="manual-heading">
            <h2>账号密码登录</h2>
          </div>

          <el-radio-group v-model="form.principalType" size="small" class="identity-switch">
            <el-radio-button value="TENANT_MEMBER">团队身份</el-radio-button>
            <el-radio-button value="PLATFORM_ADMIN">平台身份</el-radio-button>
          </el-radio-group>

          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="onSubmit">
            <el-form-item label="账号" prop="account">
              <el-input v-model="form.account" placeholder="邮箱或用户名" autocomplete="username" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                show-password
                placeholder="请输入密码"
                autocomplete="current-password"
                @keyup.enter="onSubmit"
              />
            </el-form-item>
            <el-button
              type="primary"
              class="submit-button"
              :loading="loading"
              :disabled="!!demoLoading"
              @click="onSubmit"
            >
              登录
            </el-button>
          </el-form>

          <p class="switch">还没有账号？<router-link to="/register">去注册</router-link></p>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { HttpError } from '@/api/http'
import type { PrincipalType } from '@/types/api'
import DemoAccountGrid from './components/DemoAccountGrid.vue'
import { DEMO_PASSWORD, type DemoAccount } from './demoAccounts'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permStore = usePermissionStore()
const formRef = ref<FormInstance>()
const loading = ref(false)
const demoLoading = ref('')
const form = reactive<{ account: string; password: string; principalType: PrincipalType }>({
  account: '',
  password: '',
  principalType: 'TENANT_MEMBER'
})
const rules: FormRules = {
  account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function showError(error: unknown) {
  ElMessage.error(error instanceof HttpError ? error.message : '登录失败，请稍后重试')
}

/** 平台账号的首屏取它可见的第一个平台菜单，避免落到无权页面 */
function platformLanding() {
  const paths: string[] = []
  const walk = (nodes: typeof permStore.menus) => {
    nodes.forEach((node) => {
      if (node.path && node.visible !== false) paths.push(node.path)
      if (node.children?.length) walk(node.children)
    })
  }
  walk(permStore.menus || [])
  return paths.find((path) => path.startsWith('/platform')) || '/platform/tenants'
}

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || loading.value || demoLoading.value) return
  loading.value = true
  try {
    await userStore.login({ ...form })
    ElMessage.success('登录成功')
    const fallback = form.principalType === 'PLATFORM_ADMIN' ? platformLanding() : '/workbench'
    await router.replace((route.query.redirect as string) || fallback)
  } catch (error) {
    showError(error)
  } finally {
    loading.value = false
  }
}

async function loginDemo(account: DemoAccount) {
  if (loading.value || demoLoading.value) return
  demoLoading.value = account.id
  try {
    await userStore.login({
      account: account.account,
      password: DEMO_PASSWORD,
      principalType: account.principalType
    })
    ElMessage.success(`已进入${account.role}视角`)
    await router.replace(account.landingPath)
  } catch (error) {
    showError(error)
  } finally {
    demoLoading.value = ''
  }
}
</script>

<style scoped>
.login {
  min-height: 100vh;
  display: grid;
  place-items: center;
  box-sizing: border-box;
  padding: 32px;
  background-color: var(--tc-bg);
  background-image:
    linear-gradient(var(--tc-border) 1px, transparent 1px),
    linear-gradient(90deg, var(--tc-border) 1px, transparent 1px);
  background-size: 32px 32px;
  background-position: -1px -1px;
}

/* 纸张压住网格：中间是内容，边缘才露出底纹 */
.card {
  width: min(940px, 100%);
  padding: 30px 32px 26px;
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  background: var(--tc-surface);
  box-shadow: var(--tc-shadow-lift);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 22px;
  border-bottom: 1px solid var(--tc-border);
}

.logo {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: var(--tc-ink);
  color: var(--tc-accent);
  font-family: var(--tc-font-figure);
  font-size: 18px;
  font-weight: 500;
}

h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.brand p {
  margin: 3px 0 0;
  color: var(--tc-text-muted);
  font-size: 12px;
}

.environment {
  margin-left: auto;
  padding: 3px 8px;
  border: 1px solid var(--tc-border);
  border-radius: 4px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
  font-weight: 500;
}

.login-content {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(250px, 0.8fr);
  gap: 30px;
  padding-top: 24px;
}

.manual-panel {
  padding-left: 30px;
  border-left: 1px solid var(--tc-border);
}

.manual-heading {
  margin-bottom: 14px;
}

.manual-heading h2 {
  margin: 0;
  color: var(--tc-text);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.identity-switch {
  width: 100%;
  margin-bottom: 18px;
}

.identity-switch :deep(.el-radio-button) {
  width: 50%;
}

.identity-switch :deep(.el-radio-button__inner) {
  width: 100%;
}

.submit-button {
  width: 100%;
  margin-top: 3px;
}

.switch {
  margin: 17px 0 0;
  color: var(--tc-text-muted);
  font-size: 12px;
  text-align: center;
}

.switch a {
  color: var(--tc-primary);
  text-decoration: none;
}

.switch a:hover {
  text-decoration: underline;
}

@media (max-width: 800px) {
  .login {
    padding: 18px;
  }
  .card {
    padding: 22px;
  }
  .login-content {
    grid-template-columns: 1fr;
  }
  .manual-panel {
    padding: 24px 0 0;
    border-top: 1px solid var(--tc-border);
    border-left: none;
  }
}
</style>
