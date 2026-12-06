<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>套餐管理</h2>
        <p>维护租户套餐、价格与资源上限</p>
      </div>
      <el-button type="primary" @click="openCreate">新增套餐</el-button>
    </div>

    <div class="grid-4">
      <div v-for="pkg in packages" :key="pkg.id" class="card package-card">
        <div class="flex-between">
          <div>
            <div class="pkg-name">{{ pkg.name }}</div>
            <div class="tiny muted">{{ pkg.code }}</div>
          </div>
          <el-tag :type="pkg.status === 1 ? 'success' : 'info'" effect="plain" round size="small">
            {{ pkg.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </div>
        <div class="pkg-price">
          ¥ {{ Number(pkg.priceMonth || 0).toLocaleString() }}<span class="tiny muted"> / 月</span>
        </div>
        <div class="tiny muted">年付 ¥ {{ Number(pkg.priceYear || 0).toLocaleString() }}</div>
        <div class="pkg-meta">
          <span>{{ pkg.seatLimit }} 成员</span>
          <span>{{ pkg.projectLimit }} 项目</span>
          <span>{{ formatStorage(pkg.storageLimitMb) }}</span>
        </div>
        <div class="pkg-desc">{{ pkg.description || '暂无套餐说明' }}</div>
        <div class="pkg-actions">
          <el-button link type="primary" @click="openEdit(pkg)">编辑</el-button>
          <el-button v-if="pkg.status === 1" link type="danger" @click="disable(pkg)">停用</el-button>
        </div>
      </div>
      <el-empty v-if="!loading && !packages.length" description="暂无套餐" />
    </div>

    <div class="card card-pad">
      <div class="card-title">套餐明细</div>
      <el-table v-loading="loading" :data="packages" style="width: 100%">
        <el-table-column prop="name" label="套餐" min-width="140" />
        <el-table-column prop="code" label="编码" width="120" />
        <el-table-column label="月付" width="110">
          <template #default="{ row }">¥ {{ Number(row.priceMonth || 0).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column label="年付" width="120">
          <template #default="{ row }">¥ {{ Number(row.priceYear || 0).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column prop="seatLimit" label="成员上限" width="100" />
        <el-table-column prop="projectLimit" label="项目上限" width="100" />
        <el-table-column label="存储" width="110">
          <template #default="{ row }">{{ formatStorage(row.storageLimitMb) }}</template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 1" link type="danger" @click="disable(row)">停用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑套餐' : '新增套餐'" width="620px">
      <el-form :model="form" label-width="100px">
        <div class="grid-2">
          <el-form-item label="套餐编码" required>
            <el-input v-model="form.code" placeholder="例如：TEAM" />
          </el-form-item>
          <el-form-item label="套餐名称" required>
            <el-input v-model="form.name" placeholder="例如：团队版" />
          </el-form-item>
          <el-form-item label="月付价格">
            <el-input-number v-model="form.priceMonth" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="年付价格">
            <el-input-number v-model="form.priceYear" :min="0" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="成员上限">
            <el-input-number v-model="form.seatLimit" :min="1" style="width: 100%" />
          </el-form-item>
          <el-form-item label="项目上限">
            <el-input-number v-model="form.projectLimit" :min="1" style="width: 100%" />
          </el-form-item>
          <el-form-item label="存储 (MB)">
            <el-input-number v-model="form.storageLimitMb" :min="100" :step="512" style="width: 100%" />
          </el-form-item>
          <el-form-item label="排序">
            <el-input-number v-model="form.sort" :min="0" style="width: 100%" />
          </el-form-item>
        </div>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="套餐说明">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="套餐包含的能力说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { platformApi } from '@/api'

const packages = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const form = reactive<any>({})

const formatStorage = (mb: number) => {
  if (!mb) return '-'
  return mb >= 1024 ? `${(mb / 1024).toFixed(1)} GB` : `${mb} MB`
}

const load = async () => {
  loading.value = true
  try {
    packages.value = await platformApi.packages()
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  Object.assign(form, {
    id: null,
    code: '',
    name: '',
    priceMonth: 0,
    priceYear: 0,
    seatLimit: 20,
    projectLimit: 10,
    storageLimitMb: 5120,
    description: '',
    status: 1,
    sort: 0
  })
  dialog.value = true
}

const openEdit = (row: any) => {
  Object.assign(form, {
    id: row.id,
    code: row.code,
    name: row.name,
    priceMonth: Number(row.priceMonth || 0),
    priceYear: Number(row.priceYear || 0),
    seatLimit: row.seatLimit,
    projectLimit: row.projectLimit,
    storageLimitMb: row.storageLimitMb,
    description: row.description,
    status: row.status,
    sort: row.sort
  })
  dialog.value = true
}

const save = async () => {
  if (!form.code || !form.name) {
    ElMessage.warning('请填写套餐编码与名称')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await platformApi.updatePackage(form.id, form)
    } else {
      await platformApi.createPackage(form)
    }
    ElMessage.success('套餐已保存')
    dialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

const disable = async (row: any) => {
  await ElMessageBox.confirm(`确定停用套餐「${row.name}」吗？`, '停用套餐', { type: 'warning' })
  await platformApi.disablePackage(row.id)
  ElMessage.success('已停用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.package-card {
  padding: 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.pkg-name {
  font-size: 16px;
  font-weight: 700;
}
.pkg-price {
  font-size: 24px;
  font-weight: 750;
  letter-spacing: -0.02em;
  margin-top: 6px;
}
.pkg-meta {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 12px;
  color: #475569;
}
.pkg-meta span {
  background: #f1f5f9;
  border-radius: 6px;
  padding: 3px 8px;
}
.pkg-desc {
  font-size: 12px;
  color: var(--app-muted);
  line-height: 1.6;
  min-height: 38px;
}
.pkg-actions {
  display: flex;
  justify-content: flex-end;
}
</style>
