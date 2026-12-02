<template>
  <div class="create-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">PROJECTS / NEW</p>
        <h1>新建项目</h1>
        <p class="sub">选模板 → 填目标与周期 → 确认负责人和验收口径。创建后按模板自动生成阶段与项目角色。</p>
      </div>
      <el-button @click="router.push('/projects')">返回项目列表</el-button>
    </header>

    <el-steps :active="step" finish-status="success" align-center class="steps">
      <el-step title="选择模板" description="决定阶段与角色骨架" />
      <el-step title="项目信息" description="名称、目标、周期" />
      <el-step title="负责人" description="负责人、验收口径" />
    </el-steps>

    <section class="wizard-panel">
      <!-- 第一步：模板 -->
      <div v-show="step === 0" class="step-body">
        <div class="template-grid">
          <button
            v-for="template in templates"
            :key="template.id"
            type="button"
            class="template-card"
            :class="{ active: form.templateId === template.id }"
            @click="form.templateId = template.id"
          >
            <div class="template-top">
              <span class="mark">{{ template.tmplName.slice(0, 1) }}</span>
              <div>
                <b>{{ template.tmplName }}</b>
                <span>{{ template.tmplCode }} · v{{ template.version }}</span>
              </div>
              <el-radio :model-value="form.templateId" :value="template.id" />
            </div>
            <div class="phase-preview">
              <span v-for="phase in phasesOf(template)" :key="phase" class="phase-chip">{{ phase }}</span>
              <span v-if="phasesOf(template).length === 0" class="muted">空白模板，创建后自行加阶段</span>
            </div>
          </button>
        </div>
        <el-empty v-if="!templates.length" description="暂无可选模板" />
      </div>

      <!-- 第二步：项目信息 -->
      <div v-show="step === 1" class="step-body">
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
              placeholder="用一句话说清楚这个项目要交付什么、给谁用、怎样算成功（至少 20 字）"
            />
          </el-form-item>
          <el-form-item label="补充说明">
            <el-input v-model="form.description" type="textarea" :rows="2" placeholder="背景、约束、依赖，可后补" />
          </el-form-item>
          <div class="form-row">
            <el-form-item label="行业" prop="industry">
              <el-input v-model="form.industry" placeholder="如 软件 / 教育 / 工程" />
            </el-form-item>
            <el-form-item label="开始日期">
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" placeholder="选择开始" />
            </el-form-item>
            <el-form-item label="结束日期">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" placeholder="选择结束" />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <!-- 第三步：负责人 -->
      <div v-show="step === 2" class="step-body">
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
            <p class="field-hint">负责人会自动加入项目并授予「项目负责人」角色。</p>
          </el-form-item>
          <el-form-item label="验收口径">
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
            <el-descriptions-item label="模板">{{ selectedTemplate?.tmplName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="项目名称">{{ form.projectName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="周期">{{ form.startDate || '未定' }} → {{ form.endDate || '未定' }}</el-descriptions-item>
            <el-descriptions-item label="阶段数">{{ selectedTemplate ? phasesOf(selectedTemplate).length : 0 }}</el-descriptions-item>
            <el-descriptions-item label="项目目标" :span="2">{{ form.goal || '—' }}</el-descriptions-item>
          </el-descriptions>
        </div>
      </div>

      <footer class="wizard-foot">
        <el-button v-if="step > 0" @click="step -= 1">上一步</el-button>
        <span class="step-hint">{{ stepHint }}</span>
        <el-button v-if="step < 2" type="primary" @click="next">下一步</el-button>
        <el-button v-else type="primary" :loading="submitting" @click="submit">创建项目</el-button>
      </footer>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { projectApi, teamApi, type ProjectTemplateItem } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

/**
 * 新建项目向导：模板 → 信息 → 负责人。
 * 模板决定阶段与角色骨架，创建接口一次完成阶段、角色、权限与负责人入项目。
 */
interface MemberOption {
  id: string
  userName: string
  teamRole: string
  seatStatus?: string
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const step = ref(0)
const submitting = ref(false)
const templates = ref<ProjectTemplateItem[]>([])
const members = ref<MemberOption[]>([])
const formRef = ref<FormInstance>()

const form = reactive({
  projectName: '',
  goal: '',
  description: '',
  templateId: '',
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

const selectedTemplate = computed(() => templates.value.find((t) => t.id === form.templateId))
const memberOptions = computed(() => members.value.filter((m) => m.seatStatus === 'ACTIVE'))
const stepHint = computed(() => {
  if (step.value === 0) return '请选择一个已发布模板'
  if (step.value === 1) return '目标至少 20 字，后端会校验'
  return '确认后立即创建，阶段与角色随模板生成'
})

function phasesOf(template: ProjectTemplateItem): string[] {
  if (!template.contentJson) return []
  try {
    const parsed = JSON.parse(template.contentJson) as { phases?: string[] }
    return Array.isArray(parsed.phases) ? parsed.phases : []
  } catch {
    return []
  }
}

function roleLabel(role: string) {
  return { OWNER: '组长', ADMIN: '团队管理员', MEMBER: '团队成员' }[role] || role
}

async function next() {
  if (step.value === 0) {
    if (!form.templateId) {
      ElMessage.warning('请选择项目模板')
      return
    }
    step.value = 1
    return
  }
  if (step.value === 1) {
    const valid = await formRef.value?.validate().catch(() => false)
    if (!valid) return
    step.value = 2
  }
}

async function submit() {
  if (!form.templateId) {
    step.value = 0
    return
  }
  submitting.value = true
  try {
    const payload = {
      projectName: form.projectName,
      goal: form.goal,
      description: form.description || undefined,
      templateId: form.templateId,
      industry: form.industry || undefined,
      ownerMemberId: form.ownerMemberId || undefined,
      startDate: form.startDate || undefined,
      endDate: form.endDate || undefined,
      verifierPolicy: form.verifierPolicy,
      defaultVerifierMemberId:
        form.verifierPolicy === 'DESIGNATED' ? form.defaultVerifierMemberId || undefined : undefined
    }
    await projectApi.create(payload)
    ElMessage.success('项目已创建，阶段与角色已按模板生成')
    router.push('/projects')
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '创建项目失败')
  } finally {
    submitting.value = false
  }
}

async function load() {
  try {
    const [templateList, memberList] = await Promise.all([
      projectApi.templates(),
      userStore.currentTenantId ? teamApi.members(userStore.currentTenantId) : Promise.resolve([])
    ])
    templates.value = templateList
    members.value = (memberList as MemberOption[]) || []
    const preferredTemplate = String(route.query.templateId || '')
    if (preferredTemplate && templates.value.some((t) => t.id === preferredTemplate)) {
      form.templateId = preferredTemplate
    }
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '模板或成员加载失败')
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
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  max-width: 760px;
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.7;
}
.steps {
  max-width: 780px;
  margin: 0 auto;
}
.wizard-panel {
  padding: 22px;
  border: 1px solid var(--tc-border);
  border-radius: 9px;
  background: var(--tc-surface);
}
.step-body {
  min-height: 330px;
}
.template-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.template-card {
  padding: 14px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.template-card:hover {
  border-color: var(--tc-border-strong);
}
.template-card.active {
  border-color: var(--tc-accent);
  background: var(--tc-primary-soft);
}
.template-top {
  display: flex;
  align-items: center;
  gap: 9px;
}
.template-top .mark {
  width: 30px;
  height: 30px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: var(--tc-ink);
  color: var(--tc-accent);
  font-family: var(--tc-font-figure);
}
.template-top b {
  display: block;
  font-size: 12.5px;
}
.template-top span {
  color: var(--tc-text-muted);
  font-size: 10px;
}
.template-top .el-radio {
  margin-left: auto;
  pointer-events: none;
}
.phase-preview {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 12px;
}
.phase-chip {
  padding: 2px 6px;
  border-radius: 3px;
  background: var(--tc-surface-2);
  color: var(--tc-text-secondary);
  font-size: 10px;
}
.form {
  max-width: 780px;
  margin: 0 auto;
}
.form-row {
  display: grid;
  grid-template-columns: 1.2fr 1fr 1fr;
  gap: 12px;
}
.field-hint {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.summary {
  max-width: 780px;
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
.muted {
  color: var(--tc-text-muted);
  font-size: 11px;
}
@media (max-width: 1100px) {
  .template-grid,
  .form-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
