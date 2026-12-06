<template>
  <div class="login-page">
    <div class="login-brand">
      <div class="brand-top">
        <div class="brand-logo">T</div>
        <div>
          <div class="brand-name">TeamTask</div>
          <div class="brand-sub">多租户团队任务协作系统</div>
        </div>
      </div>
      <div class="brand-copy">
        <h1>让每个团队，<br />用同一种方式推进工作。</h1>
        <p>租户、组织、项目、任务、看板、群聊与资料库一体化协作。</p>
      </div>
      <div class="brand-points">
        <div class="point"><span>01</span> 7 天试用，套餐灵活开通</div>
        <div class="point"><span>02</span> 项目自动关联群聊与资料库</div>
        <div class="point"><span>03</span> 日 / 周 / 月 / 季 / 年看板视图</div>
      </div>
      <div class="brand-footer">BS 管理端 + 微信小程序用户端</div>
    </div>

    <div class="login-form-wrap">
      <div class="login-card">
        <div class="login-title">欢迎回来</div>
        <div class="login-sub">登录后继续推进你的项目</div>

        <el-tabs v-model="tab" class="login-tabs">
          <el-tab-pane label="租户登录" name="tenant">
            <el-form :model="tenantForm" label-position="top" @submit.prevent>
              <el-form-item label="租户编码">
                <el-input v-model="tenantForm.tenantCode" size="large" placeholder="例如：XZSOFT" />
              </el-form-item>
              <el-form-item label="用户名">
                <el-input v-model="tenantForm.username" size="large" placeholder="请输入用户名" />
              </el-form-item>
              <el-form-item label="密码">
                <el-input
                  v-model="tenantForm.password"
                  size="large"
                  type="password"
                  show-password
                  placeholder="请输入密码"
                  @keyup.enter="submitTenant"
                />
              </el-form-item>
              <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="submitTenant">
                登录租户端
              </el-button>
            </el-form>
            <div class="demo-tip">
              <div class="tiny muted">演示账号</div>
              <div class="demo-line">租户编码：XZSOFT</div>
              <div class="demo-line">所有者：owner / 123456</div>
              <div class="demo-line">成员：dev01 / 123456</div>
            </div>
            <div class="register-line">
              收到邀请码？
              <el-link type="primary" @click="$router.push('/register')">注册加入团队</el-link>
            </div>
          </el-tab-pane>

          <el-tab-pane label="平台管理" name="platform">
            <el-form :model="platformForm" label-position="top" @submit.prevent>
              <el-form-item label="管理员账号">
                <el-input v-model="platformForm.username" size="large" placeholder="请输入平台管理员账号" />
              </el-form-item>
              <el-form-item label="密码">
                <el-input
                  v-model="platformForm.password"
                  size="large"
                  type="password"
                  show-password
                  placeholder="请输入密码"
                  @keyup.enter="submitPlatform"
                />
              </el-form-item>
              <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="submitPlatform">
                登录平台管理端
              </el-button>
            </el-form>
            <div class="demo-tip">
              <div class="tiny muted">演示账号</div>
              <div class="demo-line">admin / Admin@123</div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const tab = ref('tenant')
const loading = ref(false)

const tenantForm = reactive({ tenantCode: 'XZSOFT', username: 'owner', password: '123456' })
const platformForm = reactive({ username: 'admin', password: 'Admin@123' })

const redirect = (data: any) => {
  const target = (route.query.redirect as string) || (data.userType === 'PLATFORM' ? '/platform/dashboard' : '/app/dashboard')
  router.push(target)
}

const submitTenant = async () => {
  if (!tenantForm.tenantCode || !tenantForm.username || !tenantForm.password) {
    ElMessage.warning('请填写租户编码、用户名和密码')
    return
  }
  loading.value = true
  try {
    const data = await auth.loginTenant(tenantForm)
    ElMessage.success('登录成功')
    redirect(data)
  } finally {
    loading.value = false
  }
}

const submitPlatform = async () => {
  if (!platformForm.username || !platformForm.password) {
    ElMessage.warning('请填写管理员账号和密码')
    return
  }
  loading.value = true
  try {
    const data = await auth.loginPlatform(platformForm)
    ElMessage.success('登录成功')
    redirect(data)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  background: #f4f6fb;
}
.login-brand {
  position: relative;
  padding: 48px 56px;
  color: #fff;
  background:
    radial-gradient(1200px 600px at 0% 0%, rgba(96, 165, 250, 0.45), transparent 60%),
    radial-gradient(900px 500px at 100% 100%, rgba(37, 99, 235, 0.5), transparent 60%),
    linear-gradient(145deg, #0b1220 0%, #12203a 55%, #173a76 100%);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  overflow: hidden;
}
.login-brand::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.04) 1px, transparent 1px);
  background-size: 42px 42px;
  pointer-events: none;
}
.brand-top {
  display: flex;
  align-items: center;
  gap: 14px;
  position: relative;
  z-index: 1;
}
.brand-logo {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  font-weight: 800;
  box-shadow: 0 10px 30px rgba(37, 99, 235, 0.4);
}
.brand-name {
  font-size: 20px;
  font-weight: 750;
  letter-spacing: -0.02em;
}
.brand-sub {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.65);
  margin-top: 2px;
}
.brand-copy {
  position: relative;
  z-index: 1;
}
.brand-copy h1 {
  font-size: 40px;
  line-height: 1.25;
  letter-spacing: -0.04em;
  margin: 0 0 18px;
}
.brand-copy p {
  color: rgba(255, 255, 255, 0.72);
  font-size: 15px;
  line-height: 1.8;
  max-width: 420px;
  margin: 0;
}
.brand-points {
  display: flex;
  flex-direction: column;
  gap: 12px;
  position: relative;
  z-index: 1;
}
.point {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.86);
}
.point span {
  font-size: 11px;
  color: #93c5fd;
  border: 1px solid rgba(147, 197, 253, 0.4);
  border-radius: 6px;
  padding: 3px 6px;
}
.brand-footer {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.45);
  position: relative;
  z-index: 1;
}
.login-form-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
}
.login-card {
  width: 420px;
  max-width: 100%;
  background: #fff;
  border: 1px solid var(--app-border);
  border-radius: 20px;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.1);
  padding: 32px;
}
.login-title {
  font-size: 26px;
  font-weight: 750;
  letter-spacing: -0.03em;
}
.login-sub {
  color: var(--app-muted);
  font-size: 13px;
  margin-top: 6px;
}
.login-tabs {
  margin-top: 18px;
}
.submit-btn {
  width: 100%;
  margin-top: 4px;
  border-radius: 10px;
}
.demo-tip {
  margin-top: 18px;
  background: #f8fafc;
  border: 1px dashed #dbe3ef;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.demo-line {
  font-size: 12px;
  color: #475569;
}
.register-line {
  margin-top: 14px;
  font-size: 13px;
  color: var(--app-muted);
  text-align: center;
}
@media (max-width: 1000px) {
  .login-page {
    grid-template-columns: 1fr;
  }
  .login-brand {
    display: none;
  }
}
</style>
