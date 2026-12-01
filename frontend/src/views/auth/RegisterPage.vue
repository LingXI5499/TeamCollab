<template>
  <div class="register">
    <div class="card">
      <div class="brand">
        <span class="logo">T</span>
        <div>
          <h1>创建账号</h1>
          <p>注册后由团队管理员邀请加入团队</p>
        </div>
      </div>

      <el-alert
        v-if="error"
        :title="error"
        type="error"
        show-icon
        :closable="false"
        style="margin-bottom: 16px"
      />

      <el-tabs v-model="channel" @tab-change="onChannelChange">
        <el-tab-pane label="邮箱注册" name="EMAIL" />
        <el-tab-pane label="手机注册" name="SMS" />
      </el-tabs>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="onSubmit">
        <el-form-item :label="channel === 'EMAIL' ? '邮箱' : '手机号'" prop="target">
          <el-input
            v-model="form.target"
            :placeholder="channel === 'EMAIL' ? 'name@example.com' : '11 位手机号'"
          />
        </el-form-item>

        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" maxlength="64" placeholder="请输入真实姓名" />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="8-64 位，需同时包含字母和数字"
            autocomplete="new-password"
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            placeholder="请再次输入密码"
            autocomplete="new-password"
          />
        </el-form-item>

        <el-form-item label="验证码" prop="code">
          <div class="code-line">
            <el-input
              v-model="form.code"
              maxlength="6"
              placeholder="6 位验证码"
              @keyup.enter="onSubmit"
            />
            <el-button :disabled="countdown > 0 || sending" :loading="sending" @click="sendCode">
              {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>

        <el-button type="primary" :loading="submitting" style="width: 100%" @click="onSubmit">
          注册
        </el-button>
      </el-form>

      <p class="switch">
        已有账号？
        <router-link to="/login">去登录</router-link>
      </p>

      <p class="hint">
        演示环境未接邮件/短信通道，验证码会返回在提示中，同时打印到后端日志。
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { authApi } from '@/api'
import { HttpError } from '@/api/http'

/**
 * 注册页：邮箱/手机 + 验证码。
 *
 * 后端注册接口要求邮箱与手机号至少填一个，验证码发送到实际填写的那个目标；
 * 这里用 Tab 让用户二选一，避免同时填两个却只验了一个的歧义。
 */
const router = useRouter()

const formRef = ref<FormInstance>()
const channel = ref<'EMAIL' | 'SMS'>('EMAIL')
const submitting = ref(false)
const sending = ref(false)
const error = ref('')
const countdown = ref(0)
let timer: number | undefined

const form = reactive({
  target: '',
  realName: '',
  password: '',
  confirmPassword: '',
  code: ''
})

const rules: FormRules = {
  target: [
    { required: true, message: '请输入注册账号', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        if (channel.value === 'EMAIL' && !/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(value)) {
          callback(new Error('邮箱格式不正确'))
          return
        }
        if (channel.value === 'SMS' && !/^1[3-9]\d{9}$/.test(value)) {
          callback(new Error('手机号格式不正确'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码长度必须为 8-64 个字符', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/, message: '密码必须同时包含字母和数字', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { pattern: /^\d{6}$/, message: '验证码必须是 6 位数字', trigger: 'blur' }
  ]
}

function onChannelChange() {
  form.target = ''
  form.code = ''
  error.value = ''
}

async function sendCode() {
  const target = form.target.trim()
  if (!target) {
    ElMessage.warning(channel.value === 'EMAIL' ? '请先输入邮箱' : '请先输入手机号')
    return
  }
  const valid = await formRef.value?.validateField('target').catch(() => false)
  if (!valid) return

  sending.value = true
  try {
    const result = await authApi.sendCode({
      scene: 'REGISTER',
      channel: channel.value,
      target
    })
    const debugCode = (result as { debugCode?: string }).debugCode
    ElMessage.success(debugCode ? `验证码已发送，演示码：${debugCode}` : '验证码已发送')
    startCountdown(result.resendAfter || 60)
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '发送验证码失败')
  } finally {
    sending.value = false
  }
}

function startCountdown(seconds: number) {
  countdown.value = seconds
  if (timer) {
    window.clearInterval(timer)
  }
  timer = window.setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0 && timer) {
      window.clearInterval(timer)
      timer = undefined
    }
  }, 1000)
}

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  error.value = ''
  submitting.value = true
  try {
    const target = form.target.trim()
    await authApi.register({
      email: channel.value === 'EMAIL' ? target : undefined,
      phone: channel.value === 'SMS' ? target : undefined,
      realName: form.realName.trim(),
      password: form.password,
      code: form.code.trim()
    })
    ElMessage.success('注册成功，请使用新账号登录')
    router.replace('/login')
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '注册失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => {
  if (timer) {
    window.clearInterval(timer)
  }
})
</script>

<style scoped>
.register {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 32px 16px;
  background-color: var(--tc-bg);
  background-image:
    linear-gradient(var(--tc-border) 1px, transparent 1px),
    linear-gradient(90deg, var(--tc-border) 1px, transparent 1px);
  background-size: 32px 32px;
  background-position: -1px -1px;
}

.card {
  width: 400px;
  max-width: 100%;
  padding: 32px 30px 24px;
  border: 1px solid var(--tc-border);
  border-radius: 10px;
  background: var(--tc-surface);
  box-shadow: var(--tc-shadow-lift);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 18px;
}

.logo {
  width: 40px;
  height: 40px;
  border-radius: 8px;
  background: var(--tc-ink);
  display: grid;
  place-items: center;
  font-family: var(--tc-font-figure);
  font-weight: 500;
  color: var(--tc-accent);
}

h1 {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--tc-text);
}

.brand p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--tc-text-muted);
}

.code-line {
  display: flex;
  gap: 10px;
  width: 100%;
}

.switch {
  margin: 14px 0 0;
  font-size: 12px;
  color: var(--tc-text-muted);
  text-align: center;
}

.switch a {
  color: var(--tc-primary);
  text-decoration: none;
}

.switch a:hover {
  text-decoration: underline;
}

.hint {
  margin: 10px 0 0;
  font-size: 11px;
  color: var(--tc-text-muted);
  text-align: center;
}
</style>
