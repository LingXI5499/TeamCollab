<template>
  <div class="project-board">
    <header class="head">
      <div class="head-text">
        <h1>任务看板</h1>
        <p class="sub">
          当前项目：<b>{{ activeProject?.projectName || '未选择' }}</b><span class="sep">·</span>
          我负责的任务带标记，退回必须填写原因。
        </p>
        <div class="stat-line" aria-label="任务统计">
          <span v-for="column in columns" :key="column.status">
            <strong>{{ column.tasks.length }}</strong>{{ column.label }}
          </span>
          <span class="stat-rate"><strong>{{ completionRate }}%</strong>完成率</span>
        </div>
      </div>
      <div class="head-actions">
        <el-select v-model="projectId" class="project-select" placeholder="选择项目" @change="handleProjectChange">
          <el-option
            v-for="project in myProjects"
            :key="project.projectId"
            :label="project.projectName"
            :value="project.projectId"
          />
        </el-select>
        <el-button @click="load">刷新</el-button>
        <el-button v-if="canConfigRoles" :disabled="!projectId" @click="openRoleConfig">角色权限</el-button>
        <el-button v-if="canCreate" type="primary" :disabled="!projectId" @click="openCreate">新建任务</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button size="small" @click="load">重试</el-button>
      </template>
    </el-alert>

    <el-empty v-if="!myProjects.length" description="你还没有加入任何项目，先在项目列表查看或申请加入">
      <el-button type="primary" @click="router.push('/projects')">去项目列表</el-button>
    </el-empty>

    <template v-else>
      <section v-loading="loading" class="board">
        <div v-for="column in columns" :key="column.status" class="board-col" :class="column.tone">
          <div class="board-head">
            <b><i />{{ column.label }}</b>
            <span>{{ column.tasks.length }}</span>
          </div>
          <div class="board-cards">
            <article v-for="task in column.tasks" :key="task.id" class="task-card">
              <div class="card-top">
                <span class="task-no">{{ task.taskNo }}</span>
                <el-tag v-if="isMine(task)" size="small" type="warning" effect="plain">我负责</el-tag>
                <el-tag v-else-if="task.priority" size="small" :type="priorityMeta(task.priority).type" effect="plain">
                  {{ priorityMeta(task.priority).label }}
                </el-tag>
              </div>
              <b class="task-title">{{ task.taskTitle }}</b>
              <div class="task-meta">
                <span>{{ task.assigneeName || '未分配' }}</span>
                <span :class="{ overdue: isOverdue(task) }">{{ dueLabel(task) }}</span>
              </div>
              <div class="task-foot">
                <span class="phase">{{ task.phaseName || '未分阶段' }}</span>
                <span v-if="task.status === 'BLOCKED'" class="blocked">受阻</span>
              </div>
              <div v-if="task.status === 'SUBMITTED' && canVerify" class="verify-actions">
                <el-button size="small" type="primary" :loading="acting === task.id" @click="verifyTask(task)">通过</el-button>
                <el-button size="small" :loading="acting === task.id" @click="openReject(task)">退回</el-button>
              </div>
            </article>
            <div v-if="!column.tasks.length" class="column-empty">暂无任务</div>
          </div>
        </div>
      </section>
    </template>

    <el-dialog v-model="createVisible" title="新建任务" width="520px" destroy-on-close>
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="88px">
        <el-form-item label="任务标题" prop="taskTitle">
          <el-input v-model="createForm.taskTitle" maxlength="200" show-word-limit placeholder="用一句话说清交付物" />
        </el-form-item>
        <el-form-item label="负责人" prop="assigneeId">
          <el-select v-model="createForm.assigneeId" placeholder="选择项目成员" class="full">
            <el-option v-for="member in members" :key="member.memberId" :label="member.userName" :value="member.memberId" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="createForm.priority" class="full">
            <el-option label="普通" value="NORMAL" />
            <el-option label="高" value="HIGH" />
            <el-option label="紧急" value="URGENT" />
            <el-option label="低" value="LOW" />
          </el-select>
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="createForm.dueDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" class="full" />
        </el-form-item>
        <el-form-item label="预估工时">
          <el-input-number v-model="createForm.estimateHours" :min="0.5" :max="999" :step="0.5" />
          <span class="unit">小时</span>
        </el-form-item>
        <el-form-item label="任务说明">
          <el-input v-model="createForm.taskDesc" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="验收标准、上下文或参考链接" />
        </el-form-item>
        <el-alert
          title="默认生成一条必选完成条件「完成并提交交付物」，创建后可在任务详情补充条件。"
          type="info"
          :closable="false"
          show-icon
        />
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createTask">创建任务</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rejectVisible" title="退回任务" width="440px" destroy-on-close>
      <p class="reject-tip">退回必须说明原因，任务会回到待办列，负责人可按意见修改后重新提交。</p>
      <el-input v-model="rejectReason" type="textarea" :rows="4" maxlength="300" show-word-limit placeholder="写清需要补充或修改的内容" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="acting === rejectingTask?.id" @click="rejectTask">确认退回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { projectApi, taskApi, type ProjectMemberItem, type TaskData } from '@/api'
import { HttpError, tokenStore } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 项目任务看板：完全按项目上下文加载，一次取全状态后在四列内分组。
 * 任务量在演示规模内（单项目几十条），前端分组比四次请求更稳；
 * 通过/退回走后端状态机，按钮只在有验收权限时出现。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const perm = usePermissionStore()
const loading = ref(true)
const error = ref('')
const projectId = ref('')
const tasks = ref<TaskData[]>([])
const members = ref<ProjectMemberItem[]>([])
const acting = ref('')
const canConfigRoles = computed(() => perm.hasPerm('team:role:manage'))

const myProjects = computed(() =>
  (userStore.user?.projectRoles || [])
    .slice()
    .sort((a, b) => Number(a.projectId) - Number(b.projectId))
)
const activeProject = computed(() => myProjects.value.find((item) => String(item.projectId) === String(projectId.value)))
const canVerify = computed(() => {
  if (userStore.teamRole === 'OWNER') return true
  const roles = activeProject.value?.roles || []
  return roles.includes('PROJECT_LEAD')
})
const canCreate = computed(() => {
  if (userStore.teamRole === 'OWNER') return true
  const roles = activeProject.value?.roles || []
  return roles.includes('PROJECT_LEAD') || roles.includes('PROJECT_MEMBER')
})

const priorityMeta = (value: string) =>
  ({
    LOW: { label: '低', type: 'info' as const },
    NORMAL: { label: '普通', type: 'success' as const },
    HIGH: { label: '高', type: 'warning' as const },
    URGENT: { label: '紧急', type: 'danger' as const }
  })[value] || { label: value, type: 'info' as const }

const GROUP: Record<string, string> = {
  TODO: 'TODO',
  REOPENED: 'TODO',
  REJECTED: 'TODO',
  DOING: 'DOING',
  BLOCKED: 'DOING',
  SUBMITTED: 'SUBMITTED',
  DONE: 'DONE'
}

const columns = computed(() =>
  [
    { status: 'TODO', label: '待办', tone: 'slate' },
    { status: 'DOING', label: '进行中', tone: 'teal' },
    { status: 'SUBMITTED', label: '待验收', tone: 'amber' },
    { status: 'DONE', label: '已完成', tone: 'green' }
  ].map((column) => ({
    ...column,
    tasks: tasks.value.filter((task) => GROUP[task.status] === column.status)
  }))
)

const completionRate = computed(() => {
  const total = tasks.value.length
  if (!total) return 0
  return Math.round((tasks.value.filter((task) => task.status === 'DONE').length / total) * 100)
})

function isMine(task: TaskData) {
  return String(task.assigneeId) === String(userStore.user?.id)
}

function todayLocal() {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

function isOverdue(task: TaskData) {
  return !!task.dueDate && task.status !== 'DONE' && task.dueDate < todayLocal()
}

function dueLabel(task: TaskData) {
  if (!task.dueDate) return '未设截止'
  if (task.status === 'DONE') return `${task.dueDate} 完成`
  return isOverdue(task) ? `已逾期 · ${task.dueDate}` : task.dueDate
}

async function load() {
  if (!projectId.value) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    tokenStore.saveProject(projectId.value)
    const [list, memberList] = await Promise.all([
      projectApi.tasks(projectId.value, { limit: 100 }),
      projectApi.members(projectId.value).catch(() => [])
    ])
    tasks.value = (list || []).slice().sort((a, b) => {
      if (a.status === b.status) return (a.dueDate || '9999').localeCompare(b.dueDate || '9999')
      return 0
    })
    members.value = memberList || []
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '任务看板加载失败'
  } finally {
    loading.value = false
  }
}

function handleProjectChange(value: string) {
  tokenStore.saveProject(value)
  router.replace({ path: '/tasks', query: { projectId: value } })
  load()
}

function openRoleConfig() {
  if (!projectId.value) return
  router.push(`/projects/${projectId.value}/roles`)
}

async function verifyTask(task: TaskData) {
  acting.value = task.id
  try {
    await taskApi.verify(task.id, { result: 'PASS', version: task.version })
    ElMessage.success('验收通过，任务已进入已完成')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '验收失败')
  } finally {
    acting.value = ''
  }
}

const rejectVisible = ref(false)
const rejectReason = ref('')
const rejectingTask = ref<TaskData | null>(null)

function openReject(task: TaskData) {
  rejectingTask.value = task
  rejectReason.value = ''
  rejectVisible.value = true
}

async function rejectTask() {
  if (!rejectingTask.value) return
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写退回原因')
    return
  }
  acting.value = rejectingTask.value.id
  try {
    await taskApi.reject(rejectingTask.value.id, {
      reason: rejectReason.value.trim(),
      version: rejectingTask.value.version
    })
    ElMessage.success('已退回，任务回到待办')
    rejectVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '退回失败')
  } finally {
    acting.value = ''
  }
}

const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref<FormInstance>()
const createForm = reactive({
  taskTitle: '',
  assigneeId: '',
  priority: 'NORMAL',
  dueDate: '',
  estimateHours: 4,
  taskDesc: ''
})

const createRules: FormRules = {
  taskTitle: [{ required: true, message: '请填写任务标题', trigger: 'blur' }],
  assigneeId: [{ required: true, message: '请选择负责人', trigger: 'change' }]
}

function openCreate() {
  createForm.taskTitle = ''
  createForm.assigneeId = ''
  createForm.priority = 'NORMAL'
  createForm.dueDate = ''
  createForm.estimateHours = 4
  createForm.taskDesc = ''
  createVisible.value = true
}

async function createTask() {
  if (!createFormRef.value) return
  const valid = await createFormRef.value.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await taskApi.create({
      projectId: projectId.value,
      taskTitle: createForm.taskTitle.trim(),
      taskDesc: createForm.taskDesc.trim() || undefined,
      assigneeId: createForm.assigneeId,
      priority: createForm.priority,
      dueDate: createForm.dueDate || undefined,
      estimateHours: createForm.estimateHours,
      conditions: [{ content: '完成并提交交付物', required: true }]
    })
    ElMessage.success('任务已创建')
    createVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '创建失败')
  } finally {
    creating.value = false
  }
}

onMounted(async () => {
  if (!userStore.user) await userStore.fetchProfile().catch(() => undefined)
  const fromQuery = String(route.query.projectId || '')
  const remembered = tokenStore.getProject()
  const candidates = myProjects.value.map((item) => String(item.projectId))
  projectId.value = [fromQuery, remembered].find((id) => id && candidates.includes(id)) || candidates[0] || ''
  if (projectId.value) tokenStore.saveProject(projectId.value)
  await load()
})
</script>

<style scoped>
.project-board {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}

.head-text {
  min-width: 0;
}

.head h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.2;
}

.sub {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}

.sub b {
  color: var(--tc-text);
  font-weight: 500;
}

.sub .sep {
  color: var(--tc-border-strong);
}

/* 统计压成标题下的一行，不再占四张卡 */
.stat-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 12px;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}

.stat-line span {
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
}

.stat-line span + span {
  padding-left: 14px;
  border-left: 1px solid var(--tc-border);
}

.stat-line strong {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 13px;
  font-weight: 500;
}

.stat-line .stat-rate strong {
  color: var(--tc-primary);
}

.head-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  flex: none;
}

.project-select {
  width: 190px;
}

/* 四列看板：列是浅灰底，卡片是白色信息单元 */
.board {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  min-height: max(420px, calc(100vh - 330px));
  align-items: stretch;
}

.board-col {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 300px;
  padding: 10px;
  border: 1px solid #eaecf0;
  border-radius: var(--tc-radius);
  background: var(--tc-surface-2);
}

.board-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 1px 2px 10px;
}

.board-head b {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--tc-text-secondary);
  font-size: 12px;
  font-weight: 600;
}

.board-head b i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #98a2b3;
}

.board-col.teal .board-head b i {
  background: #0e9384;
}

.board-col.amber .board-head b i {
  background: #dc6803;
}

.board-col.green .board-head b i {
  background: #067647;
}

.board-head span {
  min-width: 22px;
  padding: 1px 6px;
  border: 1px solid var(--tc-border);
  border-radius: 4px;
  background: var(--tc-surface);
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 9.5px;
  text-align: center;
}

.board-cards {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.task-card {
  padding: 11px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius-sm);
  background: var(--tc-surface);
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.04);
  cursor: default;
  transition: border-color 160ms ease, box-shadow 160ms ease;
}

.task-card:hover {
  border-color: #b2ccfb;
  box-shadow: 0 4px 10px -6px rgba(16, 24, 40, 0.12);
}

.card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  margin-bottom: 7px;
}

.task-no {
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 9.5px;
  letter-spacing: 0.02em;
}

.task-title {
  display: block;
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 500;
  line-height: 1.5;
}

.task-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
  color: var(--tc-text-secondary);
  font-size: 10.5px;
}

.overdue {
  color: var(--tc-danger);
  font-weight: 500;
}

.task-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
}

.phase {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.blocked {
  flex: none;
  color: var(--tc-danger);
}

.verify-actions {
  display: flex;
  gap: 6px;
  margin-top: 9px;
  padding-top: 8px;
  border-top: 1px solid var(--tc-border);
}

.verify-actions .el-button {
  flex: 1;
}

.column-empty {
  padding: 26px 0;
  color: var(--tc-text-muted);
  font-size: 11px;
  text-align: center;
}

.reject-tip {
  margin: 0 0 12px;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.full {
  width: 100%;
}

.unit {
  margin-left: 8px;
  color: var(--tc-text-muted);
  font-size: 12px;
}

@media (max-width: 1100px) {
  .board {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .head {
    align-items: flex-start;
    flex-direction: column;
  }
}

@media (max-width: 720px) {
  .board {
    grid-template-columns: 1fr;
  }
  .head-actions {
    width: 100%;
  }
  .project-select {
    flex: 1 1 160px;
  }
}
</style>
