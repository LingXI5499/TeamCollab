<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>租户管理</h2>
        <p>录入企业租户，自动开通 7 天试用</p>
      </div>
      <el-button type="primary" @click="openCreate">录入租户</el-button>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 14px">
        <div class="flex-center">
          <el-input v-model="query.keyword" placeholder="搜索企业名称 / 编码 / 联系人" clearable style="width: 280px" @keyup.enter="load" />
          <el-select v-model="query.status" placeholder="租户状态" clearable style="width: 140px" @change="load">
            <el-option label="试用中" value="TRIAL" />
            <el-option label="正式" value="ACTIVE" />
            <el-option label="已过期" value="EXPIRED" />
            <el-option label="已停用" value="DISABLED" />
          </el-select>
          <el-button @click="load">查询</el-button>
        </div>
        <span class="tiny muted">共 {{ total }} 个租户</span>
      </div>
      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column prop="name" label="企业名称" min-width="180">
          <template #default="{ row }">
            <div class="tenant-name">{{ row.name }}</div>
            <div class="tiny muted">{{ row.code }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="ownerName" label="所有者" width="110" />
        <el-table-column prop="contactName" label="联系人" width="110" />
        <el-table-column prop="packageName" label="套餐" width="120">
          <template #default="{ row }">{{ row.packageName || '试用版' }}</template>
        </el-table-column>
        <el-table-column prop="memberCount" label="成员" width="80" />
        <el-table-column prop="projectCount" label="项目" width="80" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><StatusTag type="tenant" :status="row.status" /></template>
        </el-table-column>
        <el-table-column prop="subscriptionEndAt" label="到期时间" width="170">
          <template #default="{ row }">{{ row.subscriptionEndAt || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="row.status !== 'DISABLED'" link type="danger" @click="changeStatus(row, 'DISABLED')">停用</el-button>
            <el-button v-else link type="success" @click="changeStatus(row, 'ACTIVE')">启用</el-button>
          </template>
        </el-table-column>
      </el-table>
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

    <el-dialog v-model="createDialog" title="录入租户" width="560px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="租户编码" required>
          <el-input v-model="form.code" placeholder="例如：XZSOFT" />
        </el-form-item>
        <el-form-item label="企业名称" required>
          <el-input v-model="form.name" placeholder="企业全称" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="form.contactName" placeholder="联系人姓名" />
        </el-form-item>
        <el-divider content-position="left">所有者账号</el-divider>
        <el-form-item label="用户名" required>
          <el-input v-model="form.ownerUsername" placeholder="租户所有者登录名" />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="form.ownerNickname" placeholder="所有者姓名" />
        </el-form-item>
        <el-form-item label="初始密码" required>
          <el-input v-model="form.ownerPassword" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="create">创建并开通试用</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="租户详情" size="460px">
      <div v-if="detail.tenant" class="stack">
        <div class="detail-title">{{ detail.tenant.name }}</div>
        <div class="tiny muted">{{ detail.tenant.code }} · {{ detail.tenant.ownerName || '-' }}</div>
        <div class="detail-grid">
          <div class="detail-item"><span>状态</span><StatusTag type="tenant" :status="detail.tenant.status" /></div>
          <div class="detail-item"><span>套餐</span><b>{{ detail.package?.name || detail.tenant.packageName || '试用版' }}</b></div>
          <div class="detail-item"><span>成员</span><b>{{ detail.memberCount }} / {{ detail.tenant.seatLimit }}</b></div>
          <div class="detail-item"><span>项目</span><b>{{ detail.projectCount }} / {{ detail.tenant.projectLimit }}</b></div>
          <div class="detail-item"><span>试用开始</span><b>{{ detail.tenant.trialStartAt || '-' }}</b></div>
          <div class="detail-item"><span>订阅到期</span><b>{{ detail.subscription?.endAt || detail.tenant.subscriptionEndAt || '-' }}</b></div>
        </div>
        <el-divider />
        <div class="card-title">订阅记录</div>
        <div v-if="detail.subscription" class="sub-card">
          <div class="flex-between">
            <b>{{ detail.package?.name || '试用版' }}</b>
            <StatusTag type="subscription" :status="detail.subscription.status" />
          </div>
          <div class="tiny muted">{{ detail.subscription.startAt }} ~ {{ detail.subscription.endAt }}</div>
        </div>
        <el-empty v-else description="暂无订阅" :image-size="60" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { platformApi } from '@/api'
import StatusTag from '@/components/StatusTag.vue'

const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const createDialog = ref(false)
const detailVisible = ref(false)
const detail = ref<any>({})
const query = reactive({ keyword: '', status: '', page: 1, size: 10 })
const form = reactive<any>({})

const load = async () => {
  loading.value = true
  try {
    const data = await platformApi.tenants(query)
    rows.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  Object.assign(form, {
    code: '',
    name: '',
    contactName: '',
    ownerUsername: '',
    ownerNickname: '',
    ownerPassword: '123456',
    remark: ''
  })
  createDialog.value = true
}

const create = async () => {
  if (!form.code || !form.name || !form.ownerUsername || !form.ownerPassword) {
    ElMessage.warning('请填写租户编码、企业名称和所有者账号')
    return
  }
  saving.value = true
  try {
    await platformApi.createTenant(form)
    ElMessage.success('租户已创建，7 天试用已开通')
    createDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

const openDetail = async (row: any) => {
  detail.value = await platformApi.tenantDetail(row.id)
  detailVisible.value = true
}

const changeStatus = async (row: any, status: string) => {
  await ElMessageBox.confirm(`确定将「${row.name}」设置为 ${status === 'DISABLED' ? '停用' : '启用'} 吗？`, '修改租户状态', { type: 'warning' })
  await platformApi.updateTenantStatus(row.id, status)
  ElMessage.success('状态已更新')
  await load()
}

onMounted(load)
</script>

<style scoped>
.tenant-name {
  font-weight: 600;
  font-size: 13.5px;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.detail-title {
  font-size: 20px;
  font-weight: 750;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-top: 8px;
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
.sub-card {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
</style>
