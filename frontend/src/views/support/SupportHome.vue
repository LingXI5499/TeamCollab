<template>
  <div class="support-home">
    <header class="page-head">
      <div>
        <h2>客服工单</h2>
        <p>提交问题、跟踪处理进度；需要客服介入排查时，可临时开放只读授权。</p>
      </div>
    </header>

    <el-tabs v-model="tab">
      <el-tab-pane label="我的工单" name="tickets">
        <div class="toolbar">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
            <el-option v-for="(v, k) in TICKET_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
          <el-button @click="reload">刷新</el-button>
          <div class="spacer" />
          <el-button type="primary" @click="createVisible = true">提交工单</el-button>
        </div>

        <AppTable
          :data="tickets"
          :total="total"
          v-model:page="page"
          v-model:size="size"
          :loading="loading"
          @update:page="load"
          @update:size="load"
        >
          <el-table-column prop="ticketNo" label="工单号" width="150">
            <template #default="{ row }"><span class="mono">{{ row.ticketNo }}</span></template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column label="分类" width="110">
            <template #default="{ row }">{{ TICKET_CATEGORY[row.category] || row.category }}</template>
          </el-table-column>
          <el-table-column label="优先级" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="(TICKET_PRIORITY[row.priority] || TICKET_PRIORITY.NORMAL).type">
                {{ (TICKET_PRIORITY[row.priority] || TICKET_PRIORITY.NORMAL).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="(TICKET_STATUS[row.status] || TICKET_STATUS.OPEN).type">
                {{ (TICKET_STATUS[row.status] || TICKET_STATUS.OPEN).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="SLA" width="90">
            <template #default="{ row }">
              <el-tag v-if="row.slaStatus === 'OVERDUE'" size="small" type="danger">超时</el-tag>
              <span v-else class="muted">正常</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" min-width="160" />
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openTicket(row)">查看</el-button>
            </template>
          </el-table-column>
        </AppTable>
      </el-tab-pane>

      <!-- 只读授权只有 OWNER/ADMIN 能审批，普通成员的工单页不展示这个 Tab，避免无权限请求刷屏 -->
      <el-tab-pane v-if="canApproveGrants" label="客服只读授权" name="grants">
        <el-alert
          type="warning"
          :closable="false"
          class="tip"
          title="授权窗口最长 24 小时"
          description="客服在工单处理中可能需要查看项目业务数据。批准后客服仅能只读访问指定范围，到期自动失效，可随时撤销。"
        />

        <AppTable
          :data="grants"
          :total="grantTotal"
          v-model:page="grantPage"
          v-model:size="grantSize"
          :loading="grantLoading"
          @update:page="loadGrants"
          @update:size="loadGrants"
        >
          <el-table-column prop="scope" label="授权范围" min-width="200" show-overflow-tooltip />
          <el-table-column prop="reason" label="申请原因" min-width="200" show-overflow-tooltip />
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="grantTag(row).type">{{ grantTag(row).label }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="有效期" min-width="180">
            <template #default="{ row }">
              {{ row.effectiveFrom?.slice(0, 16) }} ~ {{ row.effectiveTo?.slice(0, 16) }}
            </template>
          </el-table-column>
          <el-table-column label="剩余" width="110">
            <template #default="{ row }">
              <span v-if="row.remainMinutes && row.remainMinutes > 0">{{ row.remainMinutes }} 分钟</span>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <template v-if="row.requestStatus === 'REQUESTED'">
                <el-button link type="primary" @click="decide(row, true)">批准</el-button>
                <el-button link type="danger" @click="decide(row, false)">驳回</el-button>
              </template>
              <el-button
                v-else-if="row.status === 'ACTIVE' && row.requestStatus === 'APPROVED'"
                link
                type="warning"
                @click="revoke(row)"
              >
                撤销
              </el-button>
            </template>
          </el-table-column>
        </AppTable>
      </el-tab-pane>
    </el-tabs>

    <!-- 提交工单 -->
    <el-dialog v-model="createVisible" title="提交工单" width="560px" :close-on-click-modal="false">
      <el-form :model="form" label-width="90px">
        <el-form-item label="分类" required>
          <el-select v-model="form.category" style="width: 220px">
            <el-option v-for="(label, code) in TICKET_CATEGORY" :key="code" :label="label" :value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-radio-group v-model="form.priority">
            <el-radio-button value="NORMAL">普通</el-radio-button>
            <el-radio-button value="HIGH">高</el-radio-button>
            <el-radio-button value="URGENT">紧急</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标题" required>
          <el-input v-model="form.title" maxlength="128" show-word-limit />
        </el-form-item>
        <el-form-item label="问题描述" required>
          <el-input v-model="form.content" type="textarea" :rows="5" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item label="关联订单">
          <el-input v-model="form.relatedOrderNo" placeholder="选填，账单类问题建议填写" />
        </el-form-item>
        <el-form-item label="需要授权">
          <el-switch v-model="form.needGrant" />
          <span class="hint">账单/数据核对类问题，客服可能需要只读授权</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交</el-button>
      </template>
    </el-dialog>

    <!-- 工单详情 -->
    <el-drawer v-model="detailVisible" :title="detail?.ticketNo || '工单详情'" size="520px">
      <template v-if="detail">
        <div class="detail-head">
          <h3>{{ detail.title }}</h3>
          <div class="meta">
            <el-tag size="small" :type="(TICKET_STATUS[detail.status] || TICKET_STATUS.OPEN).type">
              {{ (TICKET_STATUS[detail.status] || TICKET_STATUS.OPEN).label }}
            </el-tag>
            <span class="muted">{{ TICKET_CATEGORY[detail.category] || detail.category }}</span>
            <span class="muted">{{ detail.createTime }}</span>
          </div>
        </div>

        <el-card shadow="never" class="origin">
          <div class="content">{{ detail.content }}</div>
        </el-card>

        <div class="replies">
          <div v-for="reply in detail.replies || []" :key="reply.id" class="reply">
            <div class="who">
              <el-tag size="small" :type="reply.senderType === 'PLATFORM_ADMIN' ? 'primary' : 'info'">
                {{ reply.senderType === 'PLATFORM_ADMIN' ? '客服' : '我' }}
              </el-tag>
              <span class="muted">{{ reply.createTime }}</span>
            </div>
            <div class="content">{{ reply.content }}</div>
          </div>
          <el-empty v-if="!detail.replies?.length" description="还没有回复" :image-size="60" />
        </div>

        <div v-if="detail.status !== 'CLOSED'" class="reply-box">
          <el-input v-model="replyContent" type="textarea" :rows="3" placeholder="补充说明或追问…" />
          <el-button type="primary" :loading="replying" class="send" @click="sendReply">发送</el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { HttpError } from '@/api/http'
import { usePermissionStore } from '@/stores/permission'
import {
  supportApi,
  TICKET_CATEGORY,
  TICKET_PRIORITY,
  TICKET_STATUS,
  type GrantVO,
  type TicketVO
} from '@/api/support'

/**
 * 客服中心（租户侧）：我的工单 + 客服只读授权审批。
 *
 * 两个 Tab 的业务含义不同，别混：
 *   工单——客户提问题，客服处理
 *   授权——客服要查业务数据，客户授权（≤24h，可撤销）
 */
const tab = ref('tickets')
const perm = usePermissionStore()
// 与服务端 GrantController 的 team:settings:edit 对齐：只有能审批的人看到授权 Tab
const canApproveGrants = computed(() => perm.hasPerm('team:settings:edit'))

// ===== 工单 =====
const loading = ref(false)
const tickets = ref<TicketVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ status?: string }>({})

const createVisible = ref(false)
const submitting = ref(false)
const form = reactive({
  category: 'ACCOUNT',
  priority: 'NORMAL',
  title: '',
  content: '',
  relatedOrderNo: '',
  needGrant: false
})

const detailVisible = ref(false)
const detail = ref<TicketVO | null>(null)
const replyContent = ref('')
const replying = ref(false)

// ===== 授权 =====
const grantLoading = ref(false)
const grants = ref<GrantVO[]>([])
const grantTotal = ref(0)
const grantPage = ref(1)
const grantSize = ref(20)

async function load() {
  loading.value = true
  try {
    const result = await supportApi.tickets({
      status: query.status,
      page: page.value,
      size: size.value
    })
    tickets.value = result.items
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  load()
}

async function submit() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('标题与问题描述不能为空')
    return
  }
  submitting.value = true
  try {
    await supportApi.createTicket({
      category: form.category,
      priority: form.priority,
      title: form.title,
      content: form.content,
      relatedOrderNo: form.relatedOrderNo || undefined,
      needGrant: form.needGrant ? 1 : 0
    })
    ElMessage.success('工单已提交，客服会尽快响应')
    createVisible.value = false
    form.title = ''
    form.content = ''
    form.relatedOrderNo = ''
    form.needGrant = false
    reload()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

async function openTicket(row: TicketVO) {
  detailVisible.value = true
  replyContent.value = ''
  try {
    detail.value = await supportApi.ticketDetail(row.id)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function sendReply() {
  if (!detail.value || !replyContent.value.trim()) return
  replying.value = true
  try {
    await supportApi.replyTicket(detail.value.id, { content: replyContent.value })
    replyContent.value = ''
    detail.value = await supportApi.ticketDetail(detail.value.id)
    load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    replying.value = false
  }
}

async function loadGrants() {
  grantLoading.value = true
  try {
    const result = await supportApi.grants({ page: grantPage.value, size: grantSize.value })
    grants.value = result.items
    grantTotal.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    grantLoading.value = false
  }
}

function grantTag(row: GrantVO): { label: string; type: 'success' | 'warning' | 'danger' | 'info' } {
  if (row.requestStatus === 'REQUESTED') return { label: '待审批', type: 'warning' }
  if (row.status === 'ACTIVE' && row.requestStatus === 'APPROVED') return { label: '生效中', type: 'success' }
  if (row.status === 'REVOKED') return { label: '已撤销', type: 'info' }
  if (row.status === 'EXPIRED') return { label: '已过期', type: 'info' }
  if (row.requestStatus === 'REJECTED') return { label: '已驳回', type: 'danger' }
  return { label: row.status, type: 'info' }
}

async function decide(row: GrantVO, approved: boolean) {
  try {
    await ElMessageBox.confirm(
      approved
        ? `批准后客服可在授权窗口内只读访问「${row.scope}」，窗口不超过 24 小时。确认批准？`
        : '驳回后客服将无法查看相关业务数据，确认驳回？',
      approved ? '批准只读授权' : '驳回授权',
      { type: approved ? 'warning' : 'info' }
    )
    await supportApi.approveGrant(row.id, approved, approved ? '已核实工单' : '暂不需要')
    ElMessage.success(approved ? '已批准' : '已驳回')
    loadGrants()
  } catch (e) {
    // 用户取消 ElMessageBox 会 reject 字符串 'cancel'，不要当错误弹提示
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

async function revoke(row: GrantVO) {
  try {
    await ElMessageBox.confirm('撤销后客服立即失去只读权限，确认撤销？', '撤销授权', { type: 'warning' })
    await supportApi.revokeGrant(row.id)
    ElMessage.success('已撤销')
    loadGrants()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as HttpError).message)
    }
  }
}

onMounted(() => {
  load()
  // 无审批权限的成员不请求授权列表，否则服务端 403 会弹“无权限”
  if (canApproveGrants.value) loadGrants()
})
</script>

<style scoped>
.support-home {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.page-head p {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}
.spacer {
  flex: 1;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.muted {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--tc-text-muted);
}
.tip {
  margin-bottom: 12px;
}
.detail-head h3 {
  margin: 0 0 8px;
  font-size: 16px;
  color: var(--tc-text);
}
.meta {
  display: flex;
  align-items: center;
  gap: 10px;
}
.origin {
  margin: 14px 0;
  background: var(--tc-bg);
}
.content {
  white-space: pre-wrap;
  line-height: 1.7;
  font-size: 13px;
  color: var(--tc-text);
}
.replies {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.reply {
  border-left: 3px solid var(--tc-border);
  padding-left: 10px;
}
.who {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}
.reply-box {
  margin-top: 18px;
}
.send {
  margin-top: 8px;
  float: right;
}
</style>
