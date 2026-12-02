<template>
  <div class="security-page">
    <header class="page-head">
      <div>
        <h1>账号安全</h1>
        <p>绑定可信邮箱与手机号，并为账号开启双因子验证。</p>
      </div>
      <el-button :loading="profileLoading" @click="reloadProfile">刷新</el-button>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="reloadProfile">重试</el-button>
      </template>
    </el-alert>

    <el-card v-loading="profileLoading" shadow="never">
      <template #header>联系方式</template>
      <div class="contact-row">
        <div class="contact-info">
          <span class="contact-label">邮箱</span>
          <span class="contact-value">{{ user?.email || '未绑定' }}</span>
          <el-tag v-if="user?.emailVerified" size="small" type="success" effect="plain">已验证</el-tag>
        </div>
        <el-button link type="primary" @click="openBind('EMAIL')">
          {{ user?.email ? '更换邮箱' : '绑定邮箱' }}
        </el-button>
      </div>
      <el-divider />
      <div class="contact-row">
        <div class="contact-info">
          <span class="contact-label">手机号</span>
          <span class="contact-value">{{ user?.phone || '未绑定' }}</span>
          <el-tag v-if="user?.phoneVerified" size="small" type="success" effect="plain">已验证</el-tag>
        </div>
        <el-button link type="primary" @click="openBind('PHONE')">
          {{ user?.phone ? '更换手机号' : '绑定手机号' }}
        </el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <template #header>双因子验证</template>
      <div class="totp-row">
        <div>
          <div class="totp-status">
            <el-tag size="small" :type="user?.twoFactorEnabled ? 'success' : 'info'" effect="plain">
              {{ user?.twoFactorEnabled ? '已开启' : '未开启' }}
            </el-tag>
          </div>
          <p class="totp-hint">开启后登录需要输入认证器上的 6 位动态码，当前仅支持标准 TOTP（SHA1 / 30 秒）。</p>
        </div>
        <el-button type="primary" :loading="totpLoading" @click="generateTotp">
          {{ user?.twoFactorEnabled ? '重新生成密钥' : '生成密钥' }}
        </el-button>
      </div>

      <div v-if="totpSecret" class="totp-setup">
        <el-alert type="info" :closable="false" show-icon title="请用认证器扫描或手动录入密钥，然后输入动态码完成绑定" />
        <div class="secret-line">
          <span class="secret-label">密钥</span>
          <code class="secret-value">{{ totpSecret.secret }}</code>
          <el-button link type="primary" @click="copySecret">复制</el-button>
        </div>
        <div class="secret-line">
          <span class="secret-label">otpauth</span>
          <span class="secret-url">{{ totpSecret.otpauthUrl }}</span>
        </div>
        <div class="verify-line">
          <el-input v-model="totpCode" maxlength="6" placeholder="输入 6 位动态码" style="width: 200px" />
          <el-button type="primary" :loading="totpVerifying" @click="verifyTotp">完成绑定</el-button>
        </div>
      </div>
    </el-card>

    <el-dialog v-model="bindVisible" :title="bindMode === 'EMAIL' ? '绑定邮箱' : '绑定手机号'" width="480px">
      <el-form ref="bindFormRef" :model="bindForm" :rules="bindRules" label-width="88px">
        <el-form-item :label="bindMode === 'EMAIL' ? '邮箱' : '手机号'" prop="target">
          <el-input v-model="bindForm.target" :placeholder="bindMode === 'EMAIL' ? 'name@example.com' : '11 位手机号'" />
        </el-form-item>
        <el-form-item label="验证码" prop="code">
          <div class="code-line">
            <el-input v-model="bindForm.code" maxlength="6" placeholder="6 位验证码" />
            <el-button :disabled="countdown > 0" :loading="sending" @click="sendCode">
              {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bindVisible = false">取消</el-button>
        <el-button type="primary" :loading="binding" @click="submitBind">确认绑定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { authApi, meApi, type TotpSecretItem } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const user = computed(() => userStore.user)

const profileLoading = ref(false)
const error = ref('')

const bindVisible = ref(false)
const bindMode = ref<'EMAIL' | 'PHONE'>('EMAIL')
const bindFormRef = ref<FormInstance>()
const bindForm = reactive({ target: '', code: '' })
const sending = ref(false)
const binding = ref(false)
const countdown = ref(0)
let timer: number | undefined

const bindRules: FormRules = {
  target: [{ required: true, message: '请输入绑定目标', trigger: 'blur' }],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

const totpSecret = ref<TotpSecretItem | null>(null)
const totpCode = ref('')
const totpLoading = ref(false)
const totpVerifying = ref(false)

async function reloadProfile() {
  profileLoading.value = true
  error.value = ''
  try {
    await userStore.fetchProfile()
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '加载账号资料失败'
  } finally {
    profileLoading.value = false
  }
}

function openBind(mode: 'EMAIL' | 'PHONE') {
  bindMode.value = mode
  bindForm.target = (mode === 'EMAIL' ? user.value?.email : user.value?.phone) || ''
  bindForm.code = ''
  countdown.value = 0
  bindVisible.value = true
}

async function sendCode() {
  if (!bindForm.target.trim()) {
    ElMessage.warning(bindMode.value === 'EMAIL' ? '请先输入邮箱' : '请先输入手机号')
    return
  }
  sending.value = true
  try {
    const result = await authApi.sendCode({
      scene: bindMode.value === 'EMAIL' ? 'BIND_EMAIL' : 'BIND_PHONE',
      channel: bindMode.value === 'EMAIL' ? 'EMAIL' : 'SMS',
      target: bindForm.target.trim()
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

async function submitBind() {
  const valid = await bindFormRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  binding.value = true
  try {
    await meApi.bindContact({
      email: bindMode.value === 'EMAIL' ? bindForm.target.trim() : undefined,
      phone: bindMode.value === 'PHONE' ? bindForm.target.trim() : undefined,
      code: bindForm.code.trim()
    })
    ElMessage.success('联系方式已更新')
    bindVisible.value = false
    await reloadProfile()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '绑定失败')
  } finally {
    binding.value = false
  }
}

async function generateTotp() {
  totpLoading.value = true
  try {
    totpSecret.value = await meApi.createTotpSecret()
    totpCode.value = ''
    ElMessage.success('密钥已生成，请在 10 分钟内完成验证')
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '生成密钥失败')
  } finally {
    totpLoading.value = false
  }
}

async function verifyTotp() {
  if (!/^\d{6}$/.test(totpCode.value.trim())) {
    ElMessage.warning('请输入 6 位动态码')
    return
  }
  totpVerifying.value = true
  try {
    await meApi.bindTotp({ code: totpCode.value.trim() })
    ElMessage.success('双因子验证已开启')
    totpSecret.value = null
    await reloadProfile()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '动态码校验失败')
  } finally {
    totpVerifying.value = false
  }
}

async function copySecret() {
  if (!totpSecret.value) {
    return
  }
  try {
    await navigator.clipboard.writeText(totpSecret.value.secret)
    ElMessage.success('密钥已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选择密钥复制')
  }
}

onMounted(() => {
  if (!user.value) {
    reloadProfile()
  }
})

onBeforeUnmount(() => {
  if (timer) {
    window.clearInterval(timer)
  }
})
</script>

<style scoped>
.security-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-width: 760px;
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

.contact-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.contact-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.contact-label {
  width: 64px;
  color: var(--tc-text-secondary);
  font-size: 13px;
}

.contact-value {
  color: var(--tc-text);
  font-size: 14px;
}

.totp-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.totp-status {
  margin-bottom: 6px;
}

.totp-hint {
  margin: 0;
  font-size: 12px;
  color: var(--tc-text-muted);
  max-width: 520px;
}

.totp-setup {
  margin-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.secret-line {
  display: flex;
  align-items: center;
  gap: 10px;
}

.secret-label {
  width: 64px;
  color: var(--tc-text-secondary);
  font-size: 13px;
}

.secret-value {
  padding: 4px 8px;
  background: var(--tc-surface-2);
  border-radius: 4px;
  font-size: 13px;
}

.secret-url {
  font-size: 12px;
  color: var(--tc-text-secondary);
  word-break: break-all;
}

.verify-line {
  display: flex;
  gap: 10px;
}

.code-line {
  display: flex;
  gap: 10px;
  width: 100%;
}
</style>
