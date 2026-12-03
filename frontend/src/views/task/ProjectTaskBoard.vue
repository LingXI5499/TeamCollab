<template>
  <div class="project-board">
    <header class="head">
      <div class="head-text">
        <h1>任务看板</h1>
        <p class="sub">
          当前项目：<b>{{ activeProject?.projectName || (isOwner ? '全部项目' : '未选择') }}</b><span class="sep">·</span>
          BOSS 可新建、分配、编辑、删除；成员只看到自己的任务并更新完成状态。
        </p>
        <div class="stat-line" aria-label="任务统计">
          <span v-for="column in columns" :key="column.status">
            <strong>{{ column.tasks.length }}</strong>{{ column.label }}
          </span>
          <span class="stat-rate"><strong>{{ completionRate }}%</strong>完成率</span>
        </div>
      </div>
      <div class="head-actions">
        <el-select v-model="projectId" class="project-select" :placeholder="isOwner ? '全部项目' : '选择项目'" @change="handleProjectChange">
          <el-option
            v-for="project in myProjects"
            :key="project.projectId"
            :label="project.projectName"
            :value="project.projectId"
          />
        </el-select>
        <el-button @click="load">刷新</el-button>
        <el-button v-if="isOwner" type="primary" :disabled="!projectId" @click="openCreate">
          {{ projectId ? '新建任务' : '选择项目后新建' }}
        </el-button>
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
              <div v-if="!projectId && task.projectName" class="task-project">{{ task.projectName }}</div>
              <div class="task-meta">
                <span>{{ task.assigneeName || '未分配' }}</span>
                <span :class="{ overdue: isOverdue(task) }">{{ dueLabel(task) }}</span>
              </div>
              <div class="task-foot">
                <span class="phase">{{ priorityMeta(task.priority).label }}</span>
                <el-select
                  v-if="canChangeStatus(task)"
                  :model-value="displayStatus(task.status)"
                  size="small"
                  class="status-select"
                  @change="(value: string) => changeStatus(task, value)"
                >
                  <el-option label="待办" value="TODO" />
                  <el-option label="进行中" value="DOING" />
                  <el-option label="已完成" value="DONE" />
                </el-select>
              </div>
              <div v-if="isOwner" class="task-actions">
                <el-button link type="primary" size="small" @click="openEdit(task)">编辑</el-button>
                <el-button link type="primary" size="small" @click="openAssign(task)">改派</el-button>
                <el-button link type="danger" size="small" @click="deleteTask(task)">删除</el-button>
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
          title="MVP 已取消阶段和完成条件：建任务只需选择项目和负责人，成员完成后直接改状态。"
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

    <el-dialog v-model="editVisible" title="编辑任务" width="520px" destroy-on-close>
      <el-form :model="editForm" label-width="88px">
        <el-form-item label="任务标题" required>
          <el-input v-model="editForm.taskTitle" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="editForm.priority" class="full">
            <el-option label="普通" value="NORMAL" />
            <el-option label="高" value="HIGH" />
            <el-option label="紧急" value="URGENT" />
            <el-option label="低" value="LOW" />
          </el-select>
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="editForm.dueDate" type="date" value-format="YYYY-MM-DD" class="full" />
        </el-form-item>
        <el-form-item label="任务说明">
          <el-input v-model="editForm.taskDesc" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="assignVisible" title="改派负责人" width="420px" destroy-on-close>
      <el-select v-model="assignForm.assigneeId" placeholder="选择项目成员" class="full">
        <el-option v-for="member in members" :key="member.memberId" :label="member.userName" :value="member.memberId" />
      </el-select>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAssign">确认改派</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { projectApi, taskApi, teamApi, type ProjectMemberItem, type TaskData } from '@/api'
import { HttpError, tokenStore } from '@/api/http'
import { useUserStore } from '@/stores/user'

/**
 * 任务看板：BOSS 维护任务，成员只看自己的任务并更新状态。
 * 阶段/验收已砍掉，看板只保留 待办 / 进行中 / 已完成 三列。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const loading = ref(true)
const error = ref('')
const projectId = ref('')
const tasks = ref<TaskData[]>([])
const members = ref<ProjectMemberItem[]>([])
const allProjects = ref<Array<{ id: string; projectName: string }>>([])
const acting = ref('')
const isOwner = computed(() => ['OWNER', 'TENANT_OWNER'].includes(userStore.teamRole))

const myProjects = computed(() => {
  if (isOwner.value && allProjects.value.length) {
    return [
      { projectId: '', projectName: '全部项目', roles: [] as string[] },
      ...allProjects.value.map((item) => ({
        projectId: item.id,
        projectName: item.projectName,
        roles: [] as string[]
      }))
    ]
  }
  return (userStore.user?.projectRoles || [])
    .slice()
    .sort((a, b) => Number(a.projectId) - Number(b.projectId))
})
const activeProject = computed(() => myProjects.value.find((item) => String(item.projectId) === String(projectId.value)))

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
  SUBMITTED: 'DOING',
  DONE: 'DONE'
}

const columns = computed(() =>
  [
    { status: 'TODO', label: '待办', tone: 'slate' },
    { status: 'DOING', label: '进行中', tone: 'teal' },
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
  return String(task.assigneeId) === String(userStore.user?.tenantMemberId)
}

// 历史任务还存在 SUBMITTED / BLOCKED 等状态，下拉只展示 MVP 三态
function displayStatus(status: string) {
  return GROUP[status] || status
}

function canChangeStatus(task: TaskData) {
  return isOwner.value || isMine(task)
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
  if (!projectId.value && !isOwner.value) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    if (projectId.value) {
      tokenStore.saveProject(projectId.value)
    } else {
      tokenStore.clearProject()
    }
    const list = projectId.value
      ? await projectApi.tasks(projectId.value, { limit: 100 })
      : await taskApi.all({ limit: 100 })
    tasks.value = (list || []).slice().sort((a, b) => {
      if (a.status === b.status) return (a.dueDate || '9999').localeCompare(b.dueDate || '9999')
      return 0
    })
    if (isOwner.value) {
      // BOSS 可把任务分配给本租户任意有效成员；后端在成员不是项目成员时自动补入项目
      const teamMembers = (await teamApi.members(String(userStore.user?.tenantId || ''))
        .catch(() => [])) as Array<{ id: string; userName: string; seatStatus?: string }>
      members.value = teamMembers
        .filter((member) => !member.seatStatus || member.seatStatus === 'ACTIVE')
        .map((member) => ({
          id: String(member.id),
          memberId: String(member.id),
          userName: member.userName
        }))
    } else {
      members.value = projectId.value
        ? ((await projectApi.members(projectId.value).catch(() => [])) || [])
        : []
    }
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '任务看板加载失败'
  } finally {
    loading.value = false
  }
}

function handleProjectChange(value: string) {
  if (value) {
    tokenStore.saveProject(value)
  } else {
    tokenStore.clearProject()
  }
  router.replace({ path: '/tasks', query: value ? { projectId: value } : {} })
  load()
}

async function changeStatus(task: TaskData, status: string) {
  acting.value = task.id
  try {
    await taskApi.updateStatus(task.id, { status: status as 'TODO' | 'DOING' | 'DONE', version: task.version })
    ElMessage.success('任务状态已更新')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '状态更新失败')
    await load()
  } finally {
    acting.value = ''
  }
}

async function deleteTask(task: TaskData) {
  try {
    await ElMessageBox.confirm(`确定删除任务「${task.taskTitle}」？`, '删除任务', { type: 'warning' })
  } catch {
    return
  }
  acting.value = task.id
  try {
    await taskApi.remove(task.id)
    ElMessage.success('任务已删除')
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '删除失败')
  } finally {
    acting.value = ''
  }
}

const editVisible = ref(false)
const saving = ref(false)
const editTask = ref<TaskData | null>(null)
const editForm = reactive({
  taskTitle: '',
  taskDesc: '',
  priority: 'NORMAL',
  dueDate: ''
})

async function openEdit(task: TaskData) {
  editTask.value = task
  editForm.taskTitle = task.taskTitle
  editForm.taskDesc = ''
  editForm.priority = task.priority || 'NORMAL'
  editForm.dueDate = task.dueDate || ''
  editVisible.value = true
  try {
    const detail = (await taskApi.detail(task.id, task.projectId)) as { taskDesc?: string }
    editForm.taskDesc = detail?.taskDesc || ''
  } catch {
    // 详情失败不阻塞编辑，至少标题、优先级、截止日期仍可改
  }
}

async function saveEdit() {
  if (!editTask.value) return
  if (!editForm.taskTitle.trim()) {
    ElMessage.warning('请填写任务标题')
    return
  }
  saving.value = true
  try {
    await taskApi.update(editTask.value.id, {
      taskTitle: editForm.taskTitle.trim(),
      taskDesc: editForm.taskDesc.trim() || undefined,
      priority: editForm.priority,
      dueDate: editForm.dueDate || undefined,
      version: editTask.value.version
    })
    ElMessage.success('任务已保存')
    editVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

const assignVisible = ref(false)
const assignTask = ref<TaskData | null>(null)
const assignForm = reactive({ assigneeId: '' })

async function openAssign(task: TaskData) {
  assignTask.value = task
  assignForm.assigneeId = task.assigneeId || ''
  assignVisible.value = true
  // 全部项目视图下没有统一的项目成员列表，按任务所属项目现取
  if (!isOwner.value && task.projectId && String(task.projectId) !== String(projectId.value)) {
    members.value = (await projectApi.members(task.projectId).catch(() => [])) || []
  }
}

async function saveAssign() {
  if (!assignTask.value || !assignForm.assigneeId) {
    ElMessage.warning('请选择负责人')
    return
  }
  saving.value = true
  try {
    await taskApi.assign(assignTask.value.id, {
      assigneeId: assignForm.assigneeId,
      version: assignTask.value.version
    })
    ElMessage.success('已改派')
    assignVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '改派失败')
  } finally {
    saving.value = false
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
      estimateHours: createForm.estimateHours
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
  if (isOwner.value) {
    try {
      const list = await projectApi.list()
      allProjects.value = ((list as Array<{ id: string; projectName: string }>) || [])
    } catch {
      allProjects.value = []
    }
  }
  const fromQuery = String(route.query.projectId || '')
  const remembered = tokenStore.getProject()
  const candidates = myProjects.value.map((item) => String(item.projectId))
  if (fromQuery && candidates.includes(fromQuery)) {
    projectId.value = fromQuery
  } else if (isOwner.value) {
    // BOSS 默认看全部项目，进入具体项目时再用 query 指定
    projectId.value = ''
  } else {
    projectId.value = candidates.find((id) => id && id === remembered) || candidates[0] || ''
  }
  if (projectId.value) {
    tokenStore.saveProject(projectId.value)
  } else {
    tokenStore.clearProject()
  }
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
  grid-template-columns: repeat(3, minmax(0, 1fr));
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

.task-project {
  margin-top: 5px;
  color: var(--tc-primary);
  font-size: 10px;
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

.task-actions {
  display: flex;
  gap: 4px;
  margin-top: 6px;
  padding-top: 6px;
  border-top: 1px solid var(--tc-border);
}

.status-select {
  width: 88px;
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
