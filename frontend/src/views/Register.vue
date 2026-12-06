<template>
  <div class="register-page">
    <div class="register-card card">
      <div class="brand-top">
        <div class="brand-logo">T</div>
        <div>
          <div class="brand-name">TeamTask</div>
          <div class="tiny muted">使用邀请码加入团队</div>
        </div>
      </div>
      <el-form :model="form" label-position="top" style="margin-top: 24px">
        <el-form-item label="邀请码">
          <el-input v-model="form.inviteCode" size="large" placeholder="请输入管理员提供的邀请码" />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="form.username" size="large" placeholder="登录用户名" />
        </el-form-item>
        <el-form-item label="姓名 / 昵称">
          <el-input v-model="form.nickname" size="large" placeholder="用于任务与群聊展示" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" size="large" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input v-model="form.confirmPassword" size="large" type="password" show-password placeholder="再次输入密码" />
        </el-form-item>
        <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="submit">
          注册并加入团队
        </el-button>
      </el-form>
      <div class="register-line">
        已有账号？
        <el-link type="primary" @click="$router.push('/login')">返回登录</el-link>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const form = reactive({
  inviteCode: '',
  username: '',
  nickname: '',
  password: '',
  confirmPassword: ''
})

const submit = async () => {
  if (!form.inviteCode || !form.username || !form.password) {
    ElMessage.warning('请填写邀请码、用户名和密码')
    return
  }
  if (form.password.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  if (form.password !== form.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    await auth.register({
      inviteCode: form.inviteCode,
      username: form.username,
      nickname: form.nickname,
      password: form.password
    })
    ElMessage.success('注册成功')
    router.push('/app/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background:
    radial-gradient(900px 500px at 10% 0%, rgba(191, 219, 254, 0.6), transparent 60%),
    radial-gradient(800px 500px at 90% 100%, rgba(199, 210, 254, 0.55), transparent 60%),
    #f4f6fb;
}
.register-card {
  width: 440px;
  max-width: 100%;
  padding: 32px;
  border-radius: 20px;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.1);
}
.brand-top {
  display: flex;
  align-items: center;
  gap: 12px;
}
.brand-logo {
  width: 44px;
  height: 44px;
  border-radius: 13px;
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 800;
}
.brand-name {
  font-size: 18px;
  font-weight: 750;
}
.submit-btn {
  width: 100%;
  border-radius: 10px;
  margin-top: 4px;
}
.register-line {
  margin-top: 16px;
  text-align: center;
  font-size: 13px;
  color: var(--app-muted);
}
</style>
