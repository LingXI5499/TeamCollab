<template>
  <div class="create-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">PROJECTS / NEW</p>
        <h1>新建项目</h1>
        <p class="sub">填写基本信息，确认负责人和验收口径；创建后固定生成四个阶段。</p>
      </div>
      <el-button @click="router.push('/projects')">返回项目列表</el-button>
    </header>

    <el-steps :active="step" finish-status="success" align-center class="steps">
      <el-step title="项目信息" description="名称、目标、周期" />
      <el-step title="负责人" description="负责人、验收口径" />
    </el-steps>

    <section class="wizard-panel">
      <div v-show="step === 0" class="step-body">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" class="form">
          <el-form-item label="项目名称" prop="projectName">
            <el-input v-model="form.projectName" maxlength="128" show-word-limit placeholder="例如：校园二手交易平台" />
          </el-form-item>
          <el-form-item label="项目目标" prop="goal">
            <el-input
              v-model="form.goal"
              type="textarea"
              :rows="4"
              maxlength="500"
              show-word-limit
              placeholder="说清楚这个项目要交付什么、给谁用、怎样算成功（至少 20 字）"
            />
          </el-form-item>
          <el-form-item label="补充说明">
            <el-input v-model="form.description" type="textarea" :rows="2" placeholder="背景、约束、依赖，可后补" />
          </el-form-item>
          <div class="form-row">
            <el-form-item label="行业">
              <el-input v-model="form.industry" placeholder="如 软件 / 教育 / 工程" />
            </el-form-item>
            <el-form-item label="开始日期">
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" placeholder="选择开始" />
            </el-form-item>
            <el-form-item label="结束日期">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" placeholder="选择结束" />
            </el-form-item>
          </div>
          <div class="phase-note">
            <span class="phase-note-label">创建后自动生成</span>
            <span v-for="phase in phases" :key="phase" class="phase-chip">{{ phase }}</span>
          </div>
        </el-form>
      </div>

      <div v-show="step === 1" class="step-body">
        <el-form label-width="112px" class="form">
          <el-form-item label="项目负责人">
            <el-select v-model="form.ownerMemberId" filterable placeholder="默认当前登录成员" style="width: 100%">
              <el-option
                v-for="member in memberOptions"
                :key="member.id"
                :label="`${member.userName} · ${roleLabel(member.teamRole)}`"
                :value="member.id"
              />
            </el-select>
            <p class="field-hint">负责人会自动加入项目并成为「项目负责人」。</p>
          </el-form-item>
          <el-form-item label="验收口径" class="verifier-item">
            <el-radio-group v-model="form.verifierPolicy">
              <el-radio value="PHASE_OWNER">阶段负责人验收</el-radio>
              <el-radio value="PROJECT_OWNER">项目负责人验收</el-radio>
              <el-radio value="DESIGNATED">指定验收人</el-radio>
            </el-radio-group>
            <p class="field-hint">验收人不能是任务负责人本人，后端会强制校验。</p>
          </el-form-item>
          <el-form-item v-if="form.verifierPolicy === 'DESIGNATED'" label="指定验收人">
            <el-select v-model="form.defaultVerifierMemberId" filterable placeholder="选择成员" style="width: 100%">
              <el-option v-for="member in memberOptions" :key="member.id" :label="member.userName" :value="member.id" />
            </el-select>
          </el-form-item>
        </el-form>

        <div class="summary">
          <h2>确认信息</h2>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="项目名称">{{ form.projectName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="周期">{{ form.startDate || '未定' }} → {{ form.endDate || '未定' }}</el-descriptions-item>
            <el-descriptions-item label="固定阶段" :span="2">{{ phases.join(' / ') }}</el-descriptions-item>
            <el-descriptions-item label="项目目标" :span="2">{{ form.goal || '—' }}</el-descriptions-item>
          </el-descriptions>
        </div>
      </div>

      <footer class="wizard-foot">
        <el-button v-if="step > 0" @click="step -= 1">上一步</el-button>
        <span class="step-hint">{{ stepHint }}</span>
        <el-button v-if="step < 1" type="primary" @click="next">下一步</el-button>
        <el-button v-else type="primary" :loading="submitting" @click="submit">创建项目</el-button>
      </footer>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { projectApi, teamApi } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

/**
 * 新建项目向导：信息 → 负责人。
 * 不再选择模板；阶段与两个项目角色由后端固定生成，避免“模板/自定义角色”把流程搞复杂。
 */
interface MemberOption {
  id: string
  userName: string
  teamRole: string
  seatStatus?: string
}

const router = useRouter()
const userStore = useUserStore()

const phases = ['需求与原型', '开发实现', '测试验收', '上线与复盘']
const step = ref(0)
const submitting = ref(false)
const members = ref<MemberOption[]>([])
const formRef = ref<FormInstance>()

const form = reactive({
  projectName: '',
  goal: '',
  description: '',
  industry: '',
  ownerMemberId: '',
  startDate: '',
  endDate: '',
  verifierPolicy: 'PROJECT_OWNER',
  defaultVerifierMemberId: ''
})

const rules: FormRules = {
  projectName: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  goal: [
    { required: true, message: '请填写项目目标', trigger: 'blur' },
    { min: 20, max: 500, message: '项目目标需 20–500 字', trigger: 'blur' }
  ]
}

const memberOptions = computed(() => members.value.filter((m) => m.seatStatus === 'ACTIVE'))
const stepHint = computed(() => (step.value === 0 ? '目标至少 20 字' : '确认后立即创建，阶段与角色自动生成'))

function roleLabel(role: string) {
  return { OWNER: '组长', MEMBER: '团队成员' }[role] || role
}

async function next() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  step.value = 1
}

async function submit() {
  if (!form.projectName || !form.goal) {
    step.value = 0
    return
  }
  submitting.value = true
  try {
    await projectApi.create({
      projectName: form.projectName,
      goal: form.goal,
      description: form.description || undefined,
      industry: form.industry || undefined,
      ownerMemberId: form.ownerMemberId || undefined,
      startDate: form.startDate || undefined,
      endDate: form.endDate || undefined,
      verifierPolicy: form.verifierPolicy,
      defaultVerifierMemberId:
        form.verifierPolicy === 'DESIGNATED' ? form.defaultVerifierMemberId || undefined : undefined
    })
    ElMessage.success('项目已创建，四个阶段已生成')
    router.push('/projects')
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '创建项目失败')
  } finally {
    submitting.value = false
  }
}

async function load() {
  if (!userStore.currentTenantId) return
  try {
    const memberList = await teamApi.members(userStore.currentTenantId)
    members.value = (memberList as MemberOption[]) || []
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '成员加载失败')
  }
}

onMounted(load)
</script>

<style scoped>
.create-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  display: none;
}
.page-head h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.2;
}
.sub {
  max-width: 760px;
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}
.steps {
  max-width: 560px;
  margin: 0 auto;
}
.wizard-panel {
  width: 100%;
  max-width: 1000px;
  margin: 0 auto;
  padding: 24px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.step-body {
  min-height: 300px;
}
.form {
  width: 100%;
}
.form-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.form-row :deep(.el-form-item) {
  min-width: 0;
  margin-bottom: 14px;
}
.form-row :deep(.el-date-editor) {
  width: 100%;
}
.field-hint {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.verifier-item :deep(.el-form-item__content) {
  display: block;
}
.verifier-item :deep(.el-radio-group) {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
}
.verifier-item .field-hint {
  margin-top: 8px;
}
.phase-note {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin: 4px 0 0 96px;
}
.phase-note-label {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.phase-chip {
  padding: 3px 8px;
  border-radius: 4px;
  background: var(--tc-surface-2);
  color: var(--tc-text-secondary);
  font-size: 10.5px;
}
.summary {
  width: 100%;
  margin: 22px auto 0;
  padding-top: 18px;
  border-top: 1px solid var(--tc-border);
}
.summary h2 {
  margin: 0 0 10px;
  font-size: 14px;
}
.wizard-foot {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-top: 18px;
  border-top: 1px solid var(--tc-border);
}
.step-hint {
  flex: 1;
  color: var(--tc-text-muted);
  font-size: 11px;
  text-align: center;
}
@media (max-width: 1100px) {
  .form-row {
    grid-template-columns: 1fr;
  }
}
</style>
