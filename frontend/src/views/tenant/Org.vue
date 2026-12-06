<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>组织架构</h2>
        <p>自定义部门与岗位，适配不同企业组织方式</p>
      </div>
    </div>

    <div class="grid-2">
      <div class="card card-pad">
        <div class="card-title">
          <span>部门</span>
          <el-button size="small" type="primary" @click="openDept()">新增部门</el-button>
        </div>
        <el-table v-loading="loading" :data="departments" style="width: 100%">
          <el-table-column prop="name" label="部门名称" min-width="160" />
          <el-table-column prop="sort" label="排序" width="80" />
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDept(row)">编辑</el-button>
              <el-button link type="danger" @click="removeDept(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!loading && !departments.length" description="暂无部门" :image-size="70" />
      </div>

      <div class="card card-pad">
        <div class="card-title">
          <span>岗位</span>
          <el-button size="small" type="primary" @click="openPos()">新增岗位</el-button>
        </div>
        <el-table v-loading="loading" :data="positions" style="width: 100%">
          <el-table-column prop="name" label="岗位名称" min-width="160" />
          <el-table-column prop="sort" label="排序" width="80" />
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openPos(row)">编辑</el-button>
              <el-button link type="danger" @click="removePos(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!loading && !positions.length" description="暂无岗位" :image-size="70" />
      </div>
    </div>

    <el-dialog v-model="deptDialog" :title="deptForm.id ? '编辑部门' : '新增部门'" width="440px">
      <el-form :model="deptForm" label-width="80px">
        <el-form-item label="部门名称" required>
          <el-input v-model="deptForm.name" placeholder="例如：研发部" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="deptForm.sort" :min="0" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deptDialog = false">取消</el-button>
        <el-button type="primary" @click="saveDept">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="posDialog" :title="posForm.id ? '编辑岗位' : '新增岗位'" width="440px">
      <el-form :model="posForm" label-width="80px">
        <el-form-item label="岗位名称" required>
          <el-input v-model="posForm.name" placeholder="例如：开发工程师" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="posForm.sort" :min="0" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="posDialog = false">取消</el-button>
        <el-button type="primary" @click="savePos">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'

const departments = ref<any[]>([])
const positions = ref<any[]>([])
const loading = ref(false)
const deptDialog = ref(false)
const posDialog = ref(false)
const deptForm = reactive<any>({})
const posForm = reactive<any>({})

const load = async () => {
  loading.value = true
  try {
    const [deptData, posData] = await Promise.all([tenantApi.departments(), tenantApi.positions()])
    departments.value = deptData
    positions.value = posData
  } finally {
    loading.value = false
  }
}

const openDept = (row?: any) => {
  Object.assign(deptForm, {
    id: row?.id || null,
    name: row?.name || '',
    sort: row?.sort ?? 0
  })
  deptDialog.value = true
}

const saveDept = async () => {
  if (!deptForm.name.trim()) {
    ElMessage.warning('请填写部门名称')
    return
  }
  if (deptForm.id) {
    await tenantApi.updateDepartment(deptForm.id, deptForm)
  } else {
    await tenantApi.createDepartment(deptForm)
  }
  ElMessage.success('部门已保存')
  deptDialog.value = false
  await load()
}

const removeDept = async (row: any) => {
  await ElMessageBox.confirm(`确定删除部门「${row.name}」吗？`, '删除部门', { type: 'warning' })
  await tenantApi.deleteDepartment(row.id)
  ElMessage.success('已删除')
  await load()
}

const openPos = (row?: any) => {
  Object.assign(posForm, {
    id: row?.id || null,
    name: row?.name || '',
    sort: row?.sort ?? 0
  })
  posDialog.value = true
}

const savePos = async () => {
  if (!posForm.name.trim()) {
    ElMessage.warning('请填写岗位名称')
    return
  }
  if (posForm.id) {
    await tenantApi.updatePosition(posForm.id, posForm)
  } else {
    await tenantApi.createPosition(posForm)
  }
  ElMessage.success('岗位已保存')
  posDialog.value = false
  await load()
}

const removePos = async (row: any) => {
  await ElMessageBox.confirm(`确定删除岗位「${row.name}」吗？`, '删除岗位', { type: 'warning' })
  await tenantApi.deletePosition(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>
