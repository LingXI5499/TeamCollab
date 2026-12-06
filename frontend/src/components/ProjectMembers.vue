<template>
  <div class="member-panel">
    <div class="flex-between" style="margin-bottom: 14px">
      <div>
        <div class="card-title" style="margin: 0">项目成员</div>
        <div class="tiny muted">从团队组织中选择成员加入项目</div>
      </div>
      <el-button type="primary" @click="openAdd">添加成员</el-button>
    </div>
    <el-table v-loading="loading" :data="members" style="width: 100%">
      <el-table-column prop="userName" label="成员" width="140" />
      <el-table-column prop="departmentName" label="部门" width="130" />
      <el-table-column prop="positionName" label="岗位" width="130" />
      <el-table-column prop="projectRole" label="项目角色" width="120">
        <template #default="{ row }">{{ roleLabel(row.projectRole) }}</template>
      </el-table-column>
      <el-table-column prop="createdAt" label="加入时间" width="170" />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button link type="danger" :disabled="row.projectRole === 'PM'" @click="remove(row)">
            移除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialog" title="添加项目成员" width="460px">
      <el-form label-width="90px">
        <el-form-item label="成员">
          <el-select v-model="form.userId" placeholder="选择团队成员" filterable style="width: 100%">
            <el-option
              v-for="user in candidates"
              :key="user.id"
              :label="`${user.nickname}（${user.departmentName || '未分配部门'}）`"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="项目角色">
          <el-select v-model="form.projectRole" style="width: 100%">
            <el-option label="项目经理" value="PM" />
            <el-option label="产品经理" value="PO" />
            <el-option label="开发" value="DEV" />
            <el-option label="测试" value="QA" />
            <el-option label="实施" value="IMP" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="add">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'

const props = defineProps<{ projectId: number }>()
const emit = defineEmits<{ (e: 'changed'): void }>()

const members = ref<any[]>([])
const allUsers = ref<any[]>([])
const loading = ref(false)
const dialog = ref(false)
const form = reactive<any>({ userId: null, projectRole: 'DEV' })

const roleLabel = (role: string) =>
  ({ PM: '项目经理', PO: '产品经理', DEV: '开发', QA: '测试', IMP: '实施' }[role] || role || '-')

const candidates = computed(() => {
  const joined = new Set(members.value.map((m) => m.userId))
  return allUsers.value.filter((u) => !joined.has(u.id) && u.status === 1)
})

const load = async () => {
  loading.value = true
  try {
    members.value = await tenantApi.projectMembers(props.projectId)
    allUsers.value = await tenantApi.members()
  } finally {
    loading.value = false
  }
}

const openAdd = () => {
  form.userId = null
  form.projectRole = 'DEV'
  dialog.value = true
}

const add = async () => {
  if (!form.userId) return
  await tenantApi.addProjectMember(props.projectId, form)
  ElMessage.success('成员已加入项目')
  dialog.value = false
  await load()
  emit('changed')
}

const remove = async (row: any) => {
  await ElMessageBox.confirm(`确定将「${row.userName}」移出项目吗？`, '移除成员', { type: 'warning' })
  await tenantApi.removeProjectMember(props.projectId, row.userId)
  ElMessage.success('已移除')
  await load()
  emit('changed')
}

watch(() => props.projectId, load)
onMounted(load)
</script>
