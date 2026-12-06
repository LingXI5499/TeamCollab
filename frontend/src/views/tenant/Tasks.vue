<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>任务</h2>
        <p>查看指派给我与我协作中的任务</p>
      </div>
      <el-button type="primary" @click="openCreate">新建任务</el-button>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 14px; flex-wrap: wrap; gap: 10px">
        <el-radio-group v-model="scope" @change="search">
          <el-radio-button value="my">我的任务</el-radio-button>
          <el-radio-button value="all">全部任务</el-radio-button>
        </el-radio-group>
        <div class="flex-center">
          <el-select v-model="query.projectId" placeholder="按项目筛选" clearable filterable style="width: 200px" @change="search">
            <el-option v-for="project in projects" :key="project.id" :label="project.name" :value="project.id" />
          </el-select>
          <el-select v-model="query.status" placeholder="任务状态" clearable style="width: 140px" @change="search">
            <el-option label="未开始" value="NOT_STARTED" />
            <el-option label="进行中" value="IN_PROGRESS" />
            <el-option label="逾期" value="OVERDUE" />
            <el-option label="结束" value="DONE" />
            <el-option label="归档" value="ARCHIVED" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="搜索任务标题" clearable style="width: 200px" @keyup.enter="search" />
          <el-button @click="search">查询</el-button>
        </div>
      </div>

      <TaskTable :tasks="rows" :loading="loading" :show-project="true" @open="openTask" @refresh="load" />
      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="dialog" title="新建任务" width="620px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="所属项目" required>
          <el-select v-model="form.projectId" filterable placeholder="选择项目" style="width: 100%" @change="loadProjectMembers">
            <el-option v-for="project in projects" :key="project.id" :label="project.name" :value="project.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务标题" required>
          <el-input v-model="form.title" placeholder="清晰描述要完成的事项" />
        </el-form-item>
        <el-form-item label="任务描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="补充背景与验收标准" />
        </el-form-item>
        <div class="grid-2">
          <el-form-item label="负责人">
            <el-select v-model="form.assigneeId" clearable filterable placeholder="选择项目成员" style="width: 100%">
              <el-option v-for="member in projectMembers" :key="member.userId" :label="member.userName" :value="member.userId" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级">
            <el-select v-model="form.priority" style="width: 100%">
              <el-option label="高" value="HIGH" />
              <el-option label="中" value="MEDIUM" />
              <el-option label="低" value="LOW" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始日期">
            <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="截止日期">
            <el-date-picker v-model="form.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="协作人">
          <el-select v-model="form.collaboratorIds" multiple filterable style="width: 100%">
            <el-option v-for="member in projectMembers" :key="member.userId" :label="member.userName" :value="member.userId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">创建任务</el-button>
      </template>
    </el-dialog>

    <TaskDetailDrawer v-model="detailVisible" :task-id="currentTaskId" @refresh="load" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { tenantApi } from '@/api'
import TaskTable from '@/components/TaskTable.vue'
import TaskDetailDrawer from '@/components/TaskDetailDrawer.vue'

const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const scope = ref<'my' | 'all'>('my')
const projects = ref<any[]>([])
const projectMembers = ref<any[]>([])
const query = reactive<any>({ projectId: null, status: '', keyword: '', page: 1, size: 10 })

const dialog = ref(false)
const saving = ref(false)
const form = reactive<any>({})
const detailVisible = ref(false)
const currentTaskId = ref<number>()

const load = async () => {
  loading.value = true
  try {
    const params: any = { ...query }
    if (!params.projectId) delete params.projectId
    if (!params.status) delete params.status
    if (!params.keyword) delete params.keyword
    const data = scope.value === 'my' ? await tenantApi.myTasks(params) : await tenantApi.tasks(params)
    rows.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const search = () => {
  query.page = 1
  load()
}

const openCreate = () => {
  Object.assign(form, {
    projectId: query.projectId || projects.value[0]?.id || null,
    title: '',
    description: '',
    priority: 'MEDIUM',
    assigneeId: null,
    startDate: '',
    dueDate: '',
    collaboratorIds: []
  })
  dialog.value = true
  if (form.projectId) loadProjectMembers()
}

const loadProjectMembers = async () => {
  form.assigneeId = null
  form.collaboratorIds = []
  projectMembers.value = form.projectId ? await tenantApi.projectMembers(form.projectId) : []
}

const save = async () => {
  if (!form.projectId) {
    ElMessage.warning('请选择所属项目')
    return
  }
  if (!form.title.trim()) {
    ElMessage.warning('请填写任务标题')
    return
  }
  saving.value = true
  try {
    await tenantApi.createTask(form)
    ElMessage.success('任务已创建')
    dialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

const openTask = (task: any) => {
  currentTaskId.value = task.id
  detailVisible.value = true
}

onMounted(async () => {
  projects.value = await tenantApi.projects({})
  await load()
})
</script>

<style scoped>
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
