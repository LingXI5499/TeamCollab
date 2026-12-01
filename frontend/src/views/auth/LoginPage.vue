<template>
  <div class="login">
    <div class="card">
      <div class="brand">
        <span class="logo">T</span>
        <div>
          <h1>TeamCollab</h1>
          <p>团队协作与交付管理</p>
        </div>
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

        <el-button type="primary" :loading="loading" style="width: 100%" @click="onSubmit">
          登录
        </el-button>
      </el-form>

      <p class="switch">
        还没有账号？
        <router-link to="/register">去注册</router-link>
      </p>

      <p class="hint">
        种子数据：<code>lin.zhiyuan@xingzhou.com</code> / <code>TeamCollab@2026</code>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { HttpError } from '@/api/http'

/**
 * 登录页：调 POST /api/sessions，成功后跳 redirect 或工作台。
 *
 * 这里不直接操作 localStorage，token 存取统一走 userStore → tokenStore。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  account: '',
  password: ''
})

const rules: FormRules = {
  account: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.login({ account: form.account, password: form.password })
    ElMessage.success('登录成功')
    const redirect = (route.query.redirect as string) || '/workbench'
    router.replace(redirect)
  } catch (e) {
    // 后端 401/409 的 message 可以直接展示，不要自己编文案
    ElMessage.error(e instanceof HttpError ? e.message : '登录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #0f172a, #1e293b 60%, #312e81);
}
.card {
  width: 380px;
  padding: 32px 30px 24px;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 18px 50px rgba(15, 23, 42, 0.35);
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
}
.logo {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(135deg, #7c6cff, #5eead4);
  display: grid;
  place-items: center;
  font-weight: 700;
  color: #0f172a;
}
h1 {
  margin: 0;
  font-size: 17px;
  color: #0f172a;
}
.brand p {
  margin: 2px 0 0;
  font-size: 12px;
  color: #94a3b8;
}
.switch {
  margin: 16px 0 0;
  font-size: 12px;
  color: #64748b;
  text-align: center;
}
.switch a {
  color: #5b5bd6;
  text-decoration: none;
}
.hint {
  margin: 18px 0 0;
  font-size: 11px;
  color: #94a3b8;
  text-align: center;
}
.hint code {
  background: #f1f5f9;
  padding: 1px 5px;
  border-radius: 4px;
  color: #475569;
}
</style>
