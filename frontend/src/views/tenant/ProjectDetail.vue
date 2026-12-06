<template>
  <div class="page" v-loading="loading">
    <div class="page-header">
      <div class="flex-center" style="align-items: flex-start">
        <el-button circle text @click="$router.push('/app/projects')">
          <el-icon><ArrowLeft /></el-icon>
        </el-button>
        <div>
          <div class="flex-center">
            <h2 class="detail-name">{{ project?.name || '项目详情' }}</h2>
            <StatusTag v-if="project" type="project" :status="project.status" />
          </div>
          <p>{{ project?.code }} · {{ typeLabel(project?.projectType) }} · 负责人 {{ project?.ownerName || '-' }}</p>
        </div>
      </div>
      <div v-if="auth.isAdmin" class="flex-center">
        <el-button @click="openEdit">编辑项目</el-button>
        <el-button type="danger" plain @click="archiveProject">归档项目</el-button>
      </div>
    </div>

    <div v-if="project" class="grid-4">
      <StatCard label="任务总数" :value="project.taskTotal || 0" icon="List" color="#2563eb" />
      <StatCard label="已完成" :value="project.taskDone || 0" icon="CircleCheck" color="#16a34a" />
      <StatCard label="项目成员" :value="project.memberCount || 0" icon="UserFilled" color="#7c3aed" />
      <StatCard label="完成度" :value="progress + '%'" icon="PieChart" color="#d97706" hint="按任务完成计算" />
    </div>

    <div class="card card-pad" v-if="project">
      <el-tabs v-model="tab">
        <el-tab-pane label="概览" name="overview">
          <div class="overview-grid">
            <div class="overview-main">
              <div class="card-title">项目说明</div>
              <div class="desc-box">{{ project.description || '暂无项目描述' }}</div>
              <div class="card-title" style="margin-top: 20px">项目时间</div>
              <div class="detail-grid">
                <div class="detail-item"><span>开始日期</span><b>{{ project.startDate || '-' }}</b></div>
                <div class="detail-item"><span>结束日期</span><b>{{ project.endDate || '-' }}</b></div>
                <div class="detail-item"><span>创建时间</span><b>{{ project.createdAt }}</b></div>
                <div class="detail-item"><span>项目编码</span><b>{{ project.code }}</b></div>
              </div>
              <div class="card-title" style="margin-top: 20px">任务进度</div>
              <el-progress :percentage="progress" :stroke-width="12" />
            </div>
            <div class="overview-side">
              <div class="card-title">项目成员</div>
              <div class="member-list">
                <div v-for="member in members" :key="member.id" class="member-row">
                  <el-avatar :size="30" class="avatar">{{ (member.userName || '?').slice(0, 1) }}</el-avatar>
                  <div class="member-main">
                    <div class="member-name">{{ member.userName }}</div>
                    <div class="tiny muted">{{ member.departmentName || '未分配部门' }} · {{ roleLabel(member.projectRole) }}</div>
                  </div>
                </div>
                <el-empty v-if="!members.length" description="暂无成员" :image-size="60" />
              </div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="任务" name="tasks">
          <div class="flex-between" style="margin-bottom: 14px">
            <div class="flex-center">
              <el-input v-model="taskQuery.keyword" placeholder="搜索任务" clearable style="width: 220px" @keyup.enter="loadTasks" />
              <el-select v-model="taskQuery.status" placeholder="任务状态" clearable style="width: 140px" @change="loadTasks">
                <el-option label="未开始" value="NOT_STARTED" />
                <el-option label="进行中" value="IN_PROGRESS" />
                <el-option label="逾期" value="OVERDUE" />
                <el-option label="结束" value="DONE" />
                <el-option label="归档" value="ARCHIVED" />
              </el-select>
            </div>
            <el-button type="primary" @click="openTaskCreate">新建任务</el-button>
          </div>
          <TaskTable :tasks="tasks" :loading="taskLoading" :show-project="false" @open="openTask" @refresh="loadTasks" />
          <div class="pager">
            <el-pagination
              v-model:current-page="taskQuery.page"
              v-model:page-size="taskQuery.size"
              :total="taskTotal"
              layout="total, prev, pager, next"
              @current-change="loadTasks"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="群聊" name="chat">
          <ChatPanel v-if="project.chatChannelId" :channel-id="project.chatChannelId" :channel-name="project.name + '项目群'" />
        </el-tab-pane>

        <el-tab-pane label="资料库" name="files">
          <FilePanel :project-id="project.id" />
        </el-tab-pane>

        <el-tab-pane label="过程总结" name="summary">
          <SummaryPanel :project-id="project.id" />
        </el-tab-pane>

        <el-tab-pane v-if="auth.isAdmin" label="成员管理" name="members">
          <ProjectMembers :project-id="project.id" @changed="load" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="editDialog" title="编辑项目" width="600px">
      <el-form :model="editForm" label-width="90px">
        <el-form-item label="项目名称">
          <el-input v-model="editForm.name" />
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="项目类型">
            <el-select v-model="editForm.projectType" style="width: 100%">
              <el-option v-for="item in projectTypes" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="项目状态">
            <el-select v-model="editForm.status" style="width: 100%">
              <el-option label="规划中" value="PLANNING" />
              <el-option label="进行中" value="ACTIVE" />
              <el-option label="已完成" value="COMPLETED" />
              <el-option label="已归档" value="ARCHIVED" />
            </el-select>
          </el-form-item>
          <el-form-item label="负责人">
            <el-select v-model="editForm.ownerId" filterable style="width: 100%">
              <el-option v-for="user in allUsers" :key="user.id" :label="user.nickname" :value="user.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="结束日期">
            <el-date-picker v-model="editForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="项目描述">
          <el-input v-model="editForm.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog = false">取消</el-button>
        <el-button type="primary" @click="saveProject">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="taskDialog" title="新建任务" width="620px">
      <el-form :model="taskForm" label-width="90px">
        <el-form-item label="任务标题" required>
          <el-input v-model="taskForm.title" placeholder="清晰描述要完成的事项" />
        </el-form-item>
        <el-form-item label="任务描述">
          <el-input v-model="taskForm.description" type="textarea" :rows="3" placeholder="补充背景、验收标准" />
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="负责人">
            <el-select v-model="taskForm.assigneeId" clearable filterable placeholder="选择项目成员" style="width: 100%">
              <el-option v-for="member in members" :key="member.userId" :label="member.userName" :value="member.userId" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级">
            <el-select v-model="taskForm.priority" style="width: 100%">
              <el-option label="高" value="HIGH" />
              <el-option label="中" value="MEDIUM" />
              <el-option label="低" value="LOW" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始日期">
            <el-date-picker v-model="taskForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="截止日期">
            <el-date-picker v-model="taskForm.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="协作人">
          <el-select v-model="taskForm.collaboratorIds" multiple filterable style="width: 100%">
            <el-option v-for="member in members" :key="member.userId" :label="member.userName" :value="member.userId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="taskDialog = false">取消</el-button>
        <el-button type="primary" :loading="taskSaving" @click="saveTask">创建任务</el-button>
      </template>
    </el-dialog>

    <TaskDetailDrawer v-model="detailVisible" :task-id="currentTaskId" @refresh="loadTasks" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import TaskTable from '@/components/TaskTable.vue'
import TaskDetailDrawer from '@/components/TaskDetailDrawer.vue'
import ChatPanel from '@/components/ChatPanel.vue'
import FilePanel from '@/components/FilePanel.vue'
import SummaryPanel from '@/components/SummaryPanel.vue'
import ProjectMembers from '@/components/ProjectMembers.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const projectId = Number(route.params.id)

const loading = ref(false)
const project = ref<any>(null)
const members = ref<any[]>([])
const projectTypes = ref<any[]>([])
const allUsers = ref<any[]>([])
const tab = ref('overview')

const tasks = ref<any[]>([])
const taskTotal = ref(0)
const taskLoading = ref(false)
const taskQuery = reactive({ projectId, keyword: '', status: '', page: 1, size: 10 })
const taskDialog = ref(false)
const taskSaving = ref(false)
const taskForm = reactive<any>({})
const detailVisible = ref(false)
const currentTaskId = ref<number>()

const editDialog = ref(false)
const editForm = reactive<any>({})

const progress = computed(() => {
  const total = Number(project.value?.taskTotal || 0)
  if (!total) return 0
  return Math.round((Number(project.value.taskDone || 0) * 100) / total)
})
const typeLabel = (value: string) => projectTypes.value.find((item) => item.value === value)?.label || value || '通用项目'
const roleLabel = (role: string) =>
  ({ PM: '项目经理', PO: '产品经理', DEV: '开发', QA: '测试', IMP: '实施' }[role] || role || '-')

const load = async () => {
  loading.value = true
  try {
    const data = await tenantApi.projectDetail(projectId)
    project.value = data.project
    members.value = data.members || []
  } finally {
    loading.value = false
  }
}

const loadTasks = async () => {
  taskLoading.value = true
  try {
    const data = await tenantApi.tasks(taskQuery)
    tasks.value = data.list
    taskTotal.value = data.total
  } finally {
    taskLoading.value = false
  }
}

const loadRefs = async () => {
  const [types, users] = await Promise.all([
    tenantApi.dictItems({ code: 'PROJECT_TYPE' }),
    tenantApi.members()
  ])
  projectTypes.value = types || []
  allUsers.value = users || []
}

const openEdit = () => {
  Object.assign(editForm, {
    name: project.value.name,
    description: project.value.description,
    projectType: project.value.projectType,
    status: project.value.status,
    ownerId: project.value.ownerId,
    endDate: project.value.endDate
  })
  editDialog.value = true
}

const saveProject = async () => {
  await tenantApi.updateProject(projectId, editForm)
  ElMessage.success('项目已更新')
  editDialog.value = false
  await load()
}

const archiveProject = async () => {
  await ElMessageBox.confirm(`确定归档项目「${project.value.name}」吗？`, '归档项目', { type: 'warning' })
  await tenantApi.archiveProject(projectId)
  ElMessage.success('项目已归档')
  await load()
}

const openTaskCreate = () => {
  Object.assign(taskForm, {
    projectId,
    title: '',
    description: '',
    priority: 'MEDIUM',
    assigneeId: null,
    startDate: '',
    dueDate: '',
    collaboratorIds: []
  })
  taskDialog.value = true
}

const saveTask = async () => {
  if (!taskForm.title.trim()) {
    ElMessage.warning('请填写任务标题')
    return
  }
  taskSaving.value = true
  try {
    await tenantApi.createTask(taskForm)
    ElMessage.success('任务已创建')
    taskDialog.value = false
    await Promise.all([load(), loadTasks()])
  } finally {
    taskSaving.value = false
  }
}

const openTask = (task: any) => {
  currentTaskId.value = task.id
  detailVisible.value = true
}

onMounted(async () => {
  await Promise.all([load(), loadRefs(), loadTasks()])
})
</script>

<style scoped>
.detail-name {
  margin: 0;
  font-size: 22px;
  font-weight: 750;
}
.overview-grid {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 24px;
}
.desc-box {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  font-size: 13.5px;
  line-height: 1.7;
  white-space: pre-wrap;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.detail-item {
  background: #f8fafc;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--app-muted);
}
.detail-item b {
  color: #1e293b;
  font-size: 13px;
}
.member-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.member-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  border-radius: 10px;
  background: #f8fafc;
}
.member-main {
  min-width: 0;
}
.member-name {
  font-size: 13px;
  font-weight: 600;
}
.avatar {
  background: linear-gradient(135deg, #60a5fa, #2563eb);
  font-weight: 700;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
@media (max-width: 1000px) {
  .overview-grid {
    grid-template-columns: 1fr;
  }
}
</style>
