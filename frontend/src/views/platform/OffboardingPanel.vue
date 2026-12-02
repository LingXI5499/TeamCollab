<template>
  <div class="offboarding-page">
    <header class="page-head">
      <div>
        <h2>租户注销与数据交付</h2>
        <p>OWNER 发起注销，平台审批后打包数据；下载链接 7 天有效，物理删除保留 30 天窗口。</p>
      </div>
      <div class="head-actions">
        <el-input
          v-model="teamId"
          placeholder="团队 ID"
          style="width: 220px"
          @keyup.enter="loadList"
        />
        <el-button :loading="loading" @click="loadList">查询</el-button>
        <el-button type="primary" @click="openApply">发起注销</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false">
      <template #default>
        <el-button type="primary" link @click="loadList">重试</el-button>
      </template>
    </el-alert>

    <el-card v-loading="loading" shadow="never">
      <el-table :data="items" empty-text="该团队暂无注销申请">
        <el-table-column prop="requestNo" label="注销单号" min-width="170" />
        <el-table-column prop="reason" label="注销原因" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTagType(row.status)" effect="plain">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="数据包" width="170">
          <template #default="{ row }">
            <span v-if="row.packageExpireAt">过期：{{ formatTime(row.packageExpireAt) }}</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="驳回原因" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.rejectReason || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="canManage && row.status === 'APPLIED'"
              link
              type="primary"
              @click="review(row, 'APPROVE')"
            >
              同意
            </el-button>
            <el-button
              v-if="canManage && row.status === 'APPLIED'"
              link
              type="danger"
              @click="openReject(row)"
            >
              驳回
            </el-button>
            <el-button
              v-if="canManage && row.status === 'APPROVED'"
              link
              type="primary"
              @click="review(row, 'PACK')"
            >
              开始打包
            </el-button>
            <el-button
              v-if="canManage && row.status === 'PACKING'"
              link
              type="primary"
              @click="openReady(row)"
            >
              标记就绪
            </el-button>
            <el-button
              v-if="canManage && row.status === 'READY'"
              link
              type="primary"
              @click="review(row, 'COMPLETE')"
            >
              完成注销
            </el-button>
            <el-button
              v-if="row.status === 'READY' || row.status === 'COMPLETED'"
              link
              type="success"
              :loading="downloadingId === row.id"
              @click="download(row)"
            >
              下载数据包
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 发起注销 -->
    <el-dialog v-model="applyVisible" title="发起租户注销" width="480px">
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="注销后团队进入只读，数据包就绪后可下载，30 天后物理删除"
        style="margin-bottom: 14px"
      />
      <el-form ref="applyFormRef" :model="applyForm" :rules="applyRules" label-width="80px">
        <el-form-item label="团队 ID">
          <el-input v-model="applyForm.teamId" placeholder="请输入要注销的团队 ID" />
        </el-form-item>
        <el-form-item label="注销原因" prop="reason">
          <el-input v-model="applyForm.reason" type="textarea" :rows="4" maxlength="512" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 驳回 -->
    <el-dialog v-model="rejectVisible" title="驳回注销申请" width="460px">
      <el-form label-width="80px">
        <el-form-item label="驳回原因">
          <el-input v-model="rejectReason" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="reviewing" @click="submitReject">确认驳回</el-button>
      </template>
    </el-dialog>

    <!-- 标记数据包就绪 -->
    <el-dialog v-model="readyVisible" title="标记数据包就绪" width="480px">
      <el-form label-width="110px">
        <el-form-item label="对象存储 Key">
          <el-input v-model="packageKey" placeholder="tenant/xxx/offboarding/xxx.zip" />
        </el-form-item>
        <el-form-item label="文件大小(字节)">
          <el-input-number v-model="packageSize" :min="0" :step="1024" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="readyVisible = false">取消</el-button>
        <el-button type="primary" :loading="reviewing" @click="submitReady">确认就绪</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { offboardingApi, type OffboardingItem } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 租户注销页：OWNER 发起申请，平台账号审批与推进打包。
 *
 * 平台账号没有租户 Token，请求里显式带 X-Tenant-Id 指定目标团队，
 * 后端的租户头拦截器会以此设置租户上下文。
 */
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const canManage = permissionStore.hasPerm('platform:tenant:manage')

const teamId = ref(userStore.currentTenantId || '')
const items = ref<OffboardingItem[]>([])
const loading = ref(false)
const error = ref('')
const downloadingId = ref('')

const applyVisible = ref(false)
const applyFormRef = ref<FormInstance>()
const applying = ref(false)
const applyForm = reactive({ teamId: '', reason: '' })
const applyRules: FormRules = {
  reason: [{ required: true, message: '请输入注销原因', trigger: 'blur' }]
}

const rejectVisible = ref(false)
const reviewing = ref(false)
const rejectReason = ref('')
const activeRow = ref<OffboardingItem | null>(null)

const readyVisible = ref(false)
const packageKey = ref('')
const packageSize = ref(0)

function statusLabel(status: string) {
  return {
    APPLIED: '待审批',
    APPROVED: '已同意',
    PACKING: '打包中',
    READY: '可下载',
    COMPLETED: '已完成',
    REJECTED: '已驳回'
  }[status] || status
}

function statusTagType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  switch (status) {
    case 'APPLIED':
      return 'warning'
    case 'READY':
    case 'COMPLETED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    default:
      return 'info'
  }
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '—'
}

async function loadList() {
  if (!teamId.value.trim()) {
    error.value = '请先输入团队 ID'
    return
  }
  loading.value = true
  error.value = ''
  try {
    items.value = await offboardingApi.list(teamId.value.trim())
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '加载注销单失败'
  } finally {
    loading.value = false
  }
}

function openApply() {
  applyForm.teamId = teamId.value.trim()
  applyForm.reason = ''
  applyVisible.value = true
}

async function submitApply() {
  const valid = await applyFormRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!applyForm.teamId.trim()) {
    ElMessage.warning('请输入团队 ID')
    return
  }
  applying.value = true
  try {
    await offboardingApi.apply(applyForm.teamId.trim(), { reason: applyForm.reason.trim() })
    ElMessage.success('注销申请已提交')
    applyVisible.value = false
    teamId.value = applyForm.teamId.trim()
    await loadList()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '提交失败')
  } finally {
    applying.value = false
  }
}

async function review(row: OffboardingItem, action: 'APPROVE' | 'PACK' | 'COMPLETE') {
  reviewing.value = true
  try {
    await offboardingApi.review(row.tenantId, row.id, { action })
    ElMessage.success('操作成功')
    await loadList()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '操作失败')
  } finally {
    reviewing.value = false
  }
}

function openReject(row: OffboardingItem) {
  activeRow.value = row
  rejectReason.value = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写驳回原因')
    return
  }
  if (!activeRow.value) return
  reviewing.value = true
  try {
    await offboardingApi.review(activeRow.value.tenantId, activeRow.value.id, {
      action: 'REJECT',
      rejectReason: rejectReason.value.trim()
    })
    ElMessage.success('已驳回')
    rejectVisible.value = false
    await loadList()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '驳回失败')
  } finally {
    reviewing.value = false
  }
}

function openReady(row: OffboardingItem) {
  activeRow.value = row
  packageKey.value = ''
  packageSize.value = 0
  readyVisible.value = true
}

async function submitReady() {
  if (!packageKey.value.trim()) {
    ElMessage.warning('请填写对象存储 Key')
    return
  }
  if (!activeRow.value) return
  reviewing.value = true
  try {
    await offboardingApi.review(activeRow.value.tenantId, activeRow.value.id, {
      action: 'READY',
      dataPackageKey: packageKey.value.trim(),
      packageSize: packageSize.value
    })
    ElMessage.success('数据包已就绪')
    readyVisible.value = false
    await loadList()
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '操作失败')
  } finally {
    reviewing.value = false
  }
}

async function download(row: OffboardingItem) {
  downloadingId.value = row.id
  try {
    const result = await offboardingApi.dataPackage(row.tenantId, row.id)
    window.open(result.downloadUrl, '_blank', 'noopener')
    ElMessage.success('已生成下载链接')
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '获取下载链接失败')
  } finally {
    downloadingId.value = ''
  }
}

onMounted(() => {
  if (teamId.value) {
    loadList()
  }
})
</script>

<style scoped>
.offboarding-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.page-head h2 {
  margin: 0;
  font-size: 18px;
  color: var(--tc-text);
}

.page-head p {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--tc-text-muted);
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.muted {
  color: var(--tc-text-muted);
}
</style>
