<template>
  <div class="login-page">
    <div class="login-shell">
      <aside class="login-intro">
        <div class="intro-brand">
          <span class="logo">T</span>
          <div>
            <strong>TeamCollab</strong>
            <small>团队协作工作台</small>
          </div>
        </div>

        <div class="intro-copy">
          <h1>把项目、任务和计划，放在同一个工作台里。</h1>
          <p>项目按阶段推进，任务有验收，周计划能复盘，团队沟通不离开上下文。</p>
        </div>

        <div class="intro-list" aria-label="产品能力">
          <div class="intro-item">
            <span>项目与阶段</span>
            <small>固定四阶段，从需求到复盘一条线推进</small>
          </div>
          <div class="intro-item">
            <span>任务与验收</span>
            <small>负责人提交，验收人给结论，状态可追溯</small>
          </div>
          <div class="intro-item">
            <span>计划与群聊</span>
            <small>周计划、日安排和项目群在同一个上下文里</small>
          </div>
        </div>

        <div class="intro-foot">
          <span>TeamCollab</span>
          <span>本地演示环境</span>
        </div>
      </aside>

      <main class="login-main">
        <header class="main-head">
          <div>
            <h2>登录</h2>
            <p>使用团队账号，或选择一个演示身份直接进入。</p>
          </div>
          <span class="env-badge">DEMO</span>
        </header>

        <DemoAccountGrid
          :loading-id="demoLoading"
          :disabled="loading || !!demoLoading"
          @select="loginDemo"
        />

        <div class="divider"><span>账号密码登录</span></div>

        <section class="manual-panel" aria-label="账号密码登录">
          <div class="identity-row">
            <span class="field-label">登录身份</span>
            <el-radio-group v-model="form.principalType" size="small" class="identity-switch">
              <el-radio-button value="TENANT_MEMBER">团队身份</el-radio-button>
              <el-radio-button value="PLATFORM_ADMIN">平台身份</el-radio-button>
            </el-radio-group>
          </div>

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
              登录工作台
            </el-button>
          </el-form>

          <p class="switch">还没有账号？<router-link to="/register">去注册</router-link></p>
        </section>
      </main>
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
.login-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  box-sizing: border-box;
  padding: 32px;
  background: var(--tc-bg);
}

.login-shell {
  width: min(1100px, 100%);
  min-height: 660px;
  display: grid;
  grid-template-columns: minmax(0, 0.92fr) minmax(0, 1.08fr);
  overflow: hidden;
  border: 1px solid var(--tc-border);
  border-radius: 12px;
  background: var(--tc-surface);
  box-shadow: 0 32px 80px -40px rgba(16, 24, 40, 0.28);
}

.login-intro {
  display: flex;
  flex-direction: column;
  padding: 40px 38px 30px;
  background: #0f172a;
  color: var(--tc-ink-text);
}

.intro-brand {
  display: flex;
  align-items: center;
  gap: 11px;
}

.logo {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  flex: none;
  border-radius: 7px;
  background: var(--tc-primary);
  color: #ffffff;
  font-size: 15px;
  font-weight: 700;
}

.intro-brand div {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.intro-brand strong {
  font-size: 14.5px;
  font-weight: 600;
}

.intro-brand small {
  color: #98a2b3;
  font-size: 10.5px;
}

.intro-copy {
  margin-top: auto;
  padding-top: 56px;
}

.intro-copy h1 {
  max-width: 12.5em;
  margin: 0;
  color: #f8fafc;
  font-size: 33px;
  font-weight: 600;
  line-height: 1.24;
  letter-spacing: -0.03em;
}

.intro-copy p {
  max-width: 34em;
  margin: 16px 0 0;
  color: #98a2b3;
  font-size: 13.5px;
  line-height: 1.75;
}

.intro-list {
  margin-top: 42px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}

.intro-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 14px 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.intro-item span {
  color: #e4e7ec;
  font-size: 13px;
  font-weight: 500;
}

.intro-item small {
  color: #667085;
  font-size: 11.5px;
}

.intro-foot {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  margin-top: auto;
  padding-top: 26px;
  color: #475467;
  font-size: 10.5px;
}

.login-main {
  display: flex;
  flex-direction: column;
  padding: 42px 44px 34px;
  background: var(--tc-surface);
}

.main-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 26px;
}

.main-head h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.main-head p {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12.5px;
}

.env-badge {
  flex: none;
  padding: 3px 7px;
  border: 1px solid var(--tc-border);
  border-radius: 4px;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 9.5px;
  letter-spacing: 0.06em;
}

.divider {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 24px 0 18px;
  color: var(--tc-text-muted);
  font-size: 11px;
}

.divider::before,
.divider::after {
  content: '';
  height: 1px;
  flex: 1;
  background: var(--tc-border);
}

.manual-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.identity-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.field-label {
  color: var(--tc-text-secondary);
  font-size: 12px;
  font-weight: 500;
}

.manual-panel :deep(.el-form-item) {
  margin-bottom: 14px;
}

.manual-panel :deep(.el-form-item__label) {
  padding-bottom: 5px;
  color: var(--tc-text-secondary);
  font-size: 12px;
  font-weight: 500;
}

.submit-button {
  width: 100%;
  height: 40px;
  margin-top: 2px;
}

.switch {
  margin: 18px 0 0;
  color: var(--tc-text-muted);
  font-size: 11.5px;
  text-align: center;
}

.switch a {
  color: var(--tc-primary);
  font-weight: 500;
}

@media (max-width: 860px) {
  .login-page {
    padding: 16px;
  }
  .login-shell {
    min-height: 0;
    grid-template-columns: 1fr;
  }
  .login-intro {
    padding: 26px 26px 22px;
  }
  .intro-copy {
    padding-top: 30px;
  }
  .intro-copy h1 {
    font-size: 26px;
  }
  .intro-list,
  .intro-foot {
    display: none;
  }
  .login-main {
    padding: 28px 26px;
  }
}

@media (max-width: 520px) {
  .login-main {
    padding: 24px 20px;
  }
  .main-head h2 {
    font-size: 21px;
  }
  .identity-row {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }
}
</style>
