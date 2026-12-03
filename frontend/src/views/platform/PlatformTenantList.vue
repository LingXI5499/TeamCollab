<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <p class="eyebrow">TENANTS & SEATS</p>
        <h1>租户管理</h1>
        <p>一个团队一个租户。平台只看运营元数据与席位，不读团队任务、文档正文。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="createVisible = true">开通租户</el-button>
      </div>
    </div>

    <div class="mini-kpis">
      <div class="mini-kpi"><b class="fig">{{ summary.tenantTotal }}</b><span>租户总数</span></div>
      <div class="mini-kpi"><b class="fig">{{ summary.seatUsed }} / {{ summary.seatLimit }}</b><span>已用 / 总席位</span></div>
      <div class="mini-kpi"><b class="fig">{{ summary.tenantTotal - summary.trialTenants }}</b><span>正常租户</span></div>
      <div class="mini-kpi"><b class="fig">{{ summary.trialTenants }}</b><span>待激活</span></div>
    </div>

    <section class="table-card">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索租户 / 所有者 / 编号"
          clearable
          style="width: 230px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="reload">
          <el-option label="正常" value="ACTIVE" />
          <el-option label="待激活" value="PENDING" />
          <el-option label="已停用" value="SUSPENDED" />
        </el-select>
        <el-button @click="reload">查询</el-button>
      </div>

      <AppTable
        :data="rows"
        :total="total"
        v-model:page="page"
        v-model:size="size"
        :loading="loading"
        @update:page="load"
        @update:size="load"
      >
        <el-table-column label="租户" min-width="190">
          <template #default="{ row }">
            <div class="name-cell">
              <span class="avatar">{{ row.tenantName.slice(0, 1) }}</span>
              <div><b>{{ row.tenantName }}</b><small class="mono">{{ row.tenantCode }}</small></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="席位" width="150">
          <template #default="{ row }">
            <div class="seat-cell">
              <el-progress
                :percentage="seatPercent(row)"
                :stroke-width="5"
                :show-text="false"
                :color="seatPercent(row) >= 90 ? 'var(--tc-warning)' : 'var(--tc-primary)'"
              />
              <span class="fig">{{ row.seatUsed }} / {{ row.seatLimit }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="所有者" width="150">
          <template #default="{ row }">
            <b class="owner">{{ row.ownerName }}</b>
            <small class="owner-mail">{{ row.ownerEmail || '未填邮箱' }}</small>
          </template>
        </el-table-column>
        <el-table-column label="生命周期" width="120">
          <template #default="{ row }">
            <div class="lifecycle">
              <i v-for="i in 4" :key="i" :class="{ done: lifecycleStep(row.lifecycleStage) >= i }"></i>
              <span>{{ lifecycleStep(row.lifecycleStage) }} / 4</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="92">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近更新" width="140">
          <template #default="{ row }">{{ timeText(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              :type="row.status === 'ACTIVE' ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 'ACTIVE' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </AppTable>
    </section>

    <el-drawer v-model="detailVisible" title="租户详情" size="460px">
      <template v-if="detail">
        <div class="detail-title">
          <span class="avatar lg">{{ detail.tenantName.slice(0, 1) }}</span>
          <div><h3>{{ detail.tenantName }}</h3><p class="mono">{{ detail.tenantCode }}</p></div>
          <el-tag :type="statusType(detail.status)">{{ statusLabel(detail.status) }}</el-tag>
        </div>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="席位">{{ detail.seatUsed }} / {{ detail.seatLimit }}</el-descriptions-item>
          <el-descriptions-item label="所有者">{{ detail.ownerName }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ detail.ownerEmail || '-' }}</el-descriptions-item>
          <el-descriptions-item label="行业">{{ detail.industry || '-' }}</el-descriptions-item>
          <el-descriptions-item label="生命周期">{{ detail.lifecycleStage }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ timeText(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="激活时间">{{ timeText(detail.activatedAt) }}</el-descriptions-item>
          <el-descriptions-item label="初始化时间">{{ timeText(detail.initializedAt) }}</el-descriptions-item>
          <el-descriptions-item label="首个项目">{{ timeText(detail.firstProjectAt) }}</el-descriptions-item>
        </el-descriptions>
        <p class="drawer-note">平台只能查看元数据；成员、角色、项目初始化由团队所有者在团队端完成。</p>
      </template>
    </el-drawer>

    <el-dialog v-model="createVisible" title="开通租户" width="520px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <el-form-item label="团队名称" prop="tenantName">
          <el-input v-model="form.tenantName" placeholder="例如：星舟科技" />
        </el-form-item>
        <el-form-item label="行业"><el-input v-model="form.industry" placeholder="例如：软件 / 工程 / 法务" /></el-form-item>
        <el-form-item label="所有者" prop="ownerName"><el-input v-model="form.ownerName" /></el-form-item>
        <el-form-item label="所有者邮箱" prop="ownerEmail"><el-input v-model="form.ownerEmail" placeholder="用于发送激活邀请" /></el-form-item>
        <el-alert title="MVP 固定全能版：200 元 / 30 天 / 20 席，开通后由团队成员在订单页完成支付。" type="info" :closable="false" />
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建并发送邀请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑租户" width="480px" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="86px">
        <el-form-item label="团队名称" prop="tenantName"><el-input v-model="editForm.tenantName" /></el-form-item>
        <el-form-item label="行业"><el-input v-model="editForm.industry" /></el-form-item>
        <el-form-item label="所有者" prop="ownerName"><el-input v-model="editForm.ownerName" /></el-form-item>
        <el-form-item label="邮箱" prop="ownerEmail"><el-input v-model="editForm.ownerEmail" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import AppTable from '@/components/AppTable.vue'
import { platformOpsApi, type PlatformTenantVO } from '@/api/platform'
import { HttpError } from '@/api/http'

/**
 * 平台租户管理：列表 + 分页 + 详情 + 客服代建。
 * 席位、生命周期都来自 tenant 表，不做前端假数据。
 */
const loading = ref(false)
const rows = ref<PlatformTenantVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive<{ keyword?: string; status?: string; planCode?: string }>({})

const summary = reactive({ tenantTotal: 0, seatUsed: 0, seatLimit: 0, paidTenants: 0, trialTenants: 0 })

const detailVisible = ref(false)
const detail = ref<PlatformTenantVO | null>(null)

const createVisible = ref(false)
const creating = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({ tenantName: '', industry: '', ownerName: '', ownerEmail: '' })
const rules: FormRules = {
  tenantName: [{ required: true, message: '请输入团队名称', trigger: 'blur' }],
  ownerName: [{ required: true, message: '请输入所有者姓名', trigger: 'blur' }],
  ownerEmail: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

const editVisible = ref(false)
const saving = ref(false)
const editFormRef = ref<FormInstance>()
const editingId = ref('')
const editForm = reactive({ tenantName: '', industry: '', ownerName: '', ownerEmail: '' })
const editRules: FormRules = {
  tenantName: [{ required: true, message: '请输入团队名称', trigger: 'blur' }],
  ownerName: [{ required: true, message: '请输入所有者姓名', trigger: 'blur' }],
  ownerEmail: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const result = await platformOpsApi.tenants({
      keyword: query.keyword || undefined,
      status: query.status || undefined,
      planCode: query.planCode || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.items
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  try {
    const dashboard = await platformOpsApi.dashboard()
    Object.assign(summary, {
      tenantTotal: dashboard.tenantTotal,
      seatUsed: dashboard.seatUsed,
      seatLimit: dashboard.seatLimit,
      paidTenants: dashboard.paidTenants,
      trialTenants: dashboard.trialTenants
    })
  } catch {
    // KPI 失败不阻塞列表；列表自身会给出错误
  }
}

function reload() {
  page.value = 1
  void load()
}

function seatPercent(row: PlatformTenantVO) {
  return row.seatLimit ? Math.min(100, Math.round((row.seatUsed / row.seatLimit) * 100)) : 0
}

/** 生命周期四段：开通 → 激活 → 初始化 → 首项目，用现有字段保守映射 */
function lifecycleStep(stage: string) {
  const map: Record<string, number> = { PROVISIONED: 1, ACTIVATED: 2, INITIALIZED: 3, ACTIVE: 4 }
  return map[stage] || 1
}

function statusLabel(status: string) {
  return ({ ACTIVE: '正常', PENDING: '待激活', SUSPENDED: '已停用', CLOSED: '已注销' } as Record<string, string>)[status] || status
}

function statusType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'ACTIVE') return 'success'
  if (status === 'PENDING') return 'warning'
  if (status === 'SUSPENDED') return 'danger'
  return 'info'
}

function timeText(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

function openDetail(row: PlatformTenantVO) {
  detail.value = row
  detailVisible.value = true
}

function openEdit(row: PlatformTenantVO) {
  editingId.value = row.id
  editForm.tenantName = row.tenantName
  editForm.industry = row.industry || ''
  editForm.ownerName = row.ownerName
  editForm.ownerEmail = row.ownerEmail || ''
  editVisible.value = true
}

async function submitEdit() {
  if (!editFormRef.value) return
  const valid = await editFormRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await platformOpsApi.updateTenant(editingId.value, { ...editForm })
    ElMessage.success('租户信息已更新')
    editVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: PlatformTenantVO) {
  const next = row.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE'
  const action = next === 'SUSPENDED' ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(
      next === 'SUSPENDED'
        ? `停用后「${row.tenantName}」全体成员将无法使用业务功能，只能看到订单页。确定停用？`
        : `启用后「${row.tenantName}」恢复访问，但仍需有有效订阅才能使用业务功能。确定启用？`,
      `${action}租户`,
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await platformOpsApi.updateTenantStatus(row.id, next)
    ElMessage.success(`已${action}`)
    await Promise.all([load(), loadSummary()])
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

function resetForm() {
  formRef.value?.resetFields()
}

async function submitCreate() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await platformOpsApi.createTenant({ ...form })
    ElMessage.success('租户已创建，BOSS 激活邀请已生成（7 天有效）')
    createVisible.value = false
    await Promise.all([load(), loadSummary()])
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    creating.value = false
  }
}

onMounted(() => {
  void load()
  void loadSummary()
})
</script>

<style scoped>
.tenant-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  display: none;
}
.page-head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
  line-height: 1.2;
}
.page-head p:not(.eyebrow) {
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
  max-width: 680px;
}
.head-actions {
  display: flex;
  gap: 8px;
  flex: none;
}
.mini-kpis {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 18px;
}
.mini-kpi {
  display: flex;
  align-items: baseline;
  gap: 5px;
}
.mini-kpi + .mini-kpi {
  padding-left: 18px;
  border-left: 1px solid var(--tc-border);
}
.mini-kpi b {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 14px;
  font-weight: 500;
}
.mini-kpi span {
  color: var(--tc-text-muted);
  font-size: 11px;
}
.table-card {
  padding: 14px 15px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.name-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.avatar {
  width: 28px;
  height: 28px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--tc-primary-soft);
  color: #1d4ed8;
  font-size: 11px;
}
.avatar.lg {
  width: 38px;
  height: 38px;
  font-size: 14px;
}
.name-cell b,
.owner {
  display: block;
  color: var(--tc-text);
  font-size: 11.5px;
  font-weight: 500;
}
.name-cell small,
.owner-mail {
  display: block;
  color: var(--tc-text-muted);
  font-size: 9.5px;
  margin-top: 1px;
}
.mono { font-family: var(--tc-font-figure); }
.seat-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.seat-cell .fig { font-size: 9.5px; color: var(--tc-text-muted); text-align: right; }
.lifecycle {
  display: flex;
  align-items: center;
  gap: 3px;
}
.lifecycle i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--tc-surface-3);
}
.lifecycle i.done { background: var(--tc-primary); }
.lifecycle span {
  margin-left: 4px;
  color: var(--tc-text-muted);
  font-size: 9px;
}
.detail-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
}
.detail-title h3 { margin: 0; color: var(--tc-text); font-size: 15px; }
.detail-title p { margin: 2px 0 0; color: var(--tc-text-muted); font-size: 10px; }
.detail-title .el-tag { margin-left: auto; }
.drawer-note {
  margin-top: 14px;
  color: var(--tc-text-muted);
  font-size: 10px;
  line-height: 1.6;
}
@media (max-width: 1100px) {
  .mini-kpis { grid-template-columns: repeat(2, 1fr); }
}
</style>
