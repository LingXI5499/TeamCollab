<template>
  <div class="login">
    <div class="card">
      <div class="brand">
        <span class="logo">T</span>
        <div>
          <h1>TeamCollab</h1>
          <p>团队协作与交付管理</p>
        </div>
        <span class="environment">LOCAL DEMO</span>
      </div>

      <div class="login-content">
        <DemoAccountGrid
          :loading-id="demoLoading"
          :disabled="loading || !!demoLoading"
          @select="loginDemo"
        />

        <section class="manual-panel" aria-label="账号密码登录">
          <div class="manual-heading">
            <p class="eyebrow">ACCOUNT LOGIN</p>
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
import { HttpError } from '@/api/http'
import type { PrincipalType } from '@/types/api'
import DemoAccountGrid from './components/DemoAccountGrid.vue'
import { DEMO_PASSWORD, type DemoAccount } from './demoAccounts'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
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

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || loading.value || demoLoading.value) return
  loading.value = true
  try {
    await userStore.login({ ...form })
    ElMessage.success('登录成功')
    const fallback = form.principalType === 'PLATFORM_ADMIN' ? '/platform/orders' : '/workbench'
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
  background-color: #101923;
  background-image: linear-gradient(rgba(148, 163, 184, 0.035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.035) 1px, transparent 1px);
  background-size: 28px 28px;
}
.card {
  width: min(920px, 100%);
  padding: 28px 30px 26px;
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 20px 60px rgba(5, 15, 25, 0.28);
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 23px;
  border-bottom: 1px solid #e8edf2;
}
.logo {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #0f766e;
  color: #fff;
  font-size: 18px;
  font-weight: 600;
}
h1 {
  margin: 0;
  color: #172033;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.03em;
}
.brand p {
  margin: 3px 0 0;
  color: #94a3b8;
  font-size: 12px;
}
.environment {
  margin-left: auto;
  color: #94a3b8;
  font-size: 10px;
  font-weight: 500;
  letter-spacing: 0.12em;
}
.login-content {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(250px, 0.8fr);
  gap: 28px;
  padding-top: 25px;
}
.manual-panel {
  padding-left: 28px;
  border-left: 1px solid #e8edf2;
}
.manual-heading {
  margin-bottom: 14px;
}
.eyebrow {
  margin: 0 0 5px;
  color: #0f766e;
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.14em;
}
.manual-heading h2 {
  margin: 0;
  color: #172033;
  font-size: 17px;
  font-weight: 600;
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
  color: #94a3b8;
  font-size: 12px;
  text-align: center;
}
.switch a {
  color: #0f766e;
  text-decoration: none;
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
    border-top: 1px solid #e8edf2;
    border-left: none;
  }
}
</style>
