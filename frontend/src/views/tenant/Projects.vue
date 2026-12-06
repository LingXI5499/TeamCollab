<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>项目</h2>
        <p>创建项目后自动生成项目群聊与资料库</p>
      </div>
      <el-button v-if="auth.isAdmin" type="primary" @click="openCreate">新建项目</el-button>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 16px">
        <div class="flex-center">
          <el-input v-model="query.keyword" placeholder="搜索项目名称 / 编码" clearable style="width: 260px" @keyup.enter="load" />
          <el-select v-model="query.status" placeholder="项目状态" clearable style="width: 140px" @change="load">
            <el-option label="规划中" value="PLANNING" />
            <el-option label="进行中" value="ACTIVE" />
            <el-option label="已完成" value="COMPLETED" />
            <el-option label="已归档" value="ARCHIVED" />
          </el-select>
          <el-button @click="load">查询</el-button>
        </div>
        <span class="tiny muted">共 {{ projects.length }} 个项目</span>
      </div>

      <div v-loading="loading" class="project-grid">
        <div v-for="project in projects" :key="project.id" class="project-card" @click="openProject(project)">
          <div class="flex-between">
            <div class="project-name">{{ project.name }}</div>
            <StatusTag type="project" :status="project.status" />
          </div>
          <div class="tiny muted project-code">{{ project.code }} · {{ typeLabel(project.projectType) }}</div>
          <div class="project-desc">{{ project.description || '暂无项目描述' }}</div>
          <div class="project-progress">
            <div class="flex-between tiny muted">
              <span>任务进度</span>
              <span>{{ project.taskDone || 0 }} / {{ project.taskTotal || 0 }}</span>
            </div>
            <el-progress :percentage="progress(project)" :stroke-width="8" />
          </div>
          <div class="project-footer">
            <span class="flex-center"><el-icon><User /></el-icon>{{ project.ownerName || '未指定' }}</span>
            <span class="flex-center"><el-icon><UserFilled /></el-icon>{{ project.memberCount || 0 }} 人</span>
            <span class="flex-center"><el-icon><Calendar /></el-icon>{{ project.endDate || '未设置' }}</span>
          </div>
        </div>
        <el-empty v-if="!loading && !projects.length" description="暂无项目" />
      </div>
    </div>

    <el-dialog v-model="dialog" title="新建项目" width="640px">
      <el-form :model="form" label-width="90px">
        <div class="grid-2">
          <el-form-item label="项目名称" required>
            <el-input v-model="form.name" placeholder="例如：企业协同平台 V2" />
          </el-form-item>
          <el-form-item label="项目编码">
            <el-input v-model="form.code" placeholder="不填自动生成" />
          </el-form-item>
          <el-form-item label="项目类型">
            <el-select v-model="form.projectType" placeholder="选择项目类型" style="width: 100%">
              <el-option v-for="item in projectTypes" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="项目负责人">
            <el-select v-model="form.ownerId" placeholder="默认当前用户" clearable filterable style="width: 100%">
              <el-option v-for="user in members" :key="user.id" :label="user.nickname" :value="user.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始日期">
            <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="结束日期">
            <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="项目成员">
          <el-select v-model="form.memberIds" multiple filterable placeholder="选择参与成员" style="width: 100%">
            <el-option v-for="user in members" :key="user.id" :label="`${user.nickname}（${user.departmentName || '未分配部门'}）`" :value="user.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="项目目标、范围与交付物" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">创建项目</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const auth = useAuthStore()
const projects = ref<any[]>([])
const members = ref<any[]>([])
const projectTypes = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const query = reactive({ keyword: '', status: '' })
const form = reactive<any>({})

const typeLabel = (value: string) => projectTypes.value.find((item) => item.value === value)?.label || value || '通用项目'
const progress = (project: any) => {
  const total = Number(project.taskTotal || 0)
  if (!total) return 0
  return Math.round((Number(project.taskDone || 0) * 100) / total)
}

const load = async () => {
  loading.value = true
  try {
    projects.value = await tenantApi.projects(query)
  } finally {
    loading.value = false
  }
}

const loadRefs = async () => {
  const [users, types] = await Promise.all([
    tenantApi.members(),
    tenantApi.dictItems({ code: 'PROJECT_TYPE' })
  ])
  members.value = (users || []).filter((u: any) => u.status === 1)
  projectTypes.value = types || []
}

const openCreate = () => {
  Object.assign(form, {
    name: '',
    code: '',
    description: '',
    projectType: projectTypes.value[0]?.value || '',
    ownerId: auth.user?.userId || null,
    startDate: '',
    endDate: '',
    memberIds: []
  })
  dialog.value = true
}

const save = async () => {
  if (!form.name.trim()) {
    ElMessage.warning('请填写项目名称')
    return
  }
  saving.value = true
  try {
    const project = await tenantApi.createProject(form)
    ElMessage.success('项目已创建，项目群与资料库已自动生成')
    dialog.value = false
    await load()
    router.push(`/app/projects/${project.id}`)
  } finally {
    saving.value = false
  }
}

const openProject = (project: any) => {
  router.push(`/app/projects/${project.id}`)
}

onMounted(async () => {
  await Promise.all([load(), loadRefs()])
})
</script>

<style scoped>
.project-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  min-height: 120px;
}
.project-card {
  border: 1px solid var(--app-border);
  border-radius: 14px;
  padding: 18px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 10px;
  transition: box-shadow 0.18s ease, transform 0.18s ease, border-color 0.18s ease;
  background: #fff;
}
.project-card:hover {
  box-shadow: 0 10px 26px rgba(15, 23, 42, 0.08);
  transform: translateY(-2px);
  border-color: #c7d7f5;
}
.project-name {
  font-size: 16px;
  font-weight: 700;
}
.project-code {
  margin-top: -4px;
}
.project-desc {
  font-size: 13px;
  color: #475569;
  line-height: 1.6;
  min-height: 42px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.project-progress {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.project-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #94a3b8;
  border-top: 1px solid #f1f5f9;
  padding-top: 10px;
}
@media (max-width: 1200px) {
  .project-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 760px) {
  .project-grid {
    grid-template-columns: 1fr;
  }
}
</style>
