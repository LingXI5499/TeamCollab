<template>
  <div class="ticket-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">SUPPORT DESK</div>
        <h1>客服工单台</h1>
        <p>跨租户处理工单；内部备注只有客服可见，客户回复会把状态拉回处理中。</p>
      </div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input v-model="query.tenantId" placeholder="租户 ID" clearable style="width: 130px" @change="reload" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
          <el-option v-for="(v, k) in TICKET_STATUS" :key="k" :label="v.label" :value="k" />
        </el-select>
        <el-select v-model="query.category" placeholder="全部分类" clearable style="width: 150px" @change="reload">
          <el-option v-for="(label, code) in TICKET_CATEGORY" :key="code" :label="label" :value="code" />
        </el-select>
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
        <el-table-column label="工单号" width="150">
          <template #default="{ row }"><span class="mono">{{ row.ticketNo }}</span></template>
        </el-table-column>
        <el-table-column label="租户" width="80">
          <template #default="{ row }">{{ row.tenantId }}</template>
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
        <el-table-column label="SLA" width="80">
          <template #default="{ row }">
            <el-tag v-if="row.slaStatus === 'OVERDUE'" size="small" type="danger">超时</el-tag>
            <span v-else class="muted">正常</span>
          </template>
        </el-table-column>
        <el-table-column label="处理人" width="100">
          <template #default="{ row }">{{ row.assigneeId ? `#${row.assigneeId}` : '未分派' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" min-width="150">
          <template #default="{ row }">{{ row.createTime?.replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="open(row)">处理</el-button>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="detail?.ticketNo || '工单'" size="560px">
      <template v-if="detail">
        <h3 class="d-title">{{ detail.title }}</h3>
        <div class="d-meta">
          <el-tag size="small" :type="(TICKET_STATUS[detail.status] || TICKET_STATUS.OPEN).type">
            {{ (TICKET_STATUS[detail.status] || TICKET_STATUS.OPEN).label }}
          </el-tag>
          <span class="muted">租户 {{ detail.tenantId }}</span>
          <span class="muted">{{ TICKET_CATEGORY[detail.category] || detail.category }}</span>
        </div>

        <el-card shadow="never" class="origin">
          <div class="content">{{ detail.content }}</div>
        </el-card>

        <div class="replies">
          <div v-for="reply in detail.replies || []" :key="reply.id" class="reply" :class="{ internal: reply.isInternal === 1 }">
            <div class="r-top">
              <el-tag size="small" :type="reply.senderType === 'PLATFORM_ADMIN' ? 'primary' : 'info'">
                {{ reply.senderType === 'PLATFORM_ADMIN' ? '客服' : '客户' }}
              </el-tag>
              <el-tag v-if="reply.isInternal === 1" size="small" type="warning">内部备注</el-tag>
              <span class="muted">{{ reply.createTime?.replace('T', ' ').slice(0, 16) }}</span>
            </div>
            <div class="content">{{ reply.content }}</div>
          </div>
          <el-empty v-if="!detail.replies?.length" description="还没有回复" :image-size="60" />
        </div>

        <div class="reply-box">
          <el-input v-model="replyContent" type="textarea" :rows="3" placeholder="回复客户或记录内部备注…" />
          <div class="reply-actions">
            <el-checkbox v-model="internal">内部备注（客户不可见）</el-checkbox>
            <div class="right">
              <el-button size="small" @click="openAssign">分派</el-button>
              <el-button size="small" @click="resolve">标记已解决</el-button>
              <el-button size="small" type="primary" :loading="replying" @click="sendReply">发送</el-button>
            </div>
          </div>
        </div>
      </template>
    </el-drawer>

    <el-dialog v-model="assignVisible" title="分派工单" width="380px">
      <el-form label-width="80px">
        <el-form-item label="客服 ID">
          <el-input v-model="assigneeId" placeholder="平台账号 ID（客服列表接口待接入）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="assigning" @click="doAssign">分派</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import {
  supportApi,
  TICKET_CATEGORY,
  TICKET_PRIORITY,
  TICKET_STATUS,
  type TicketVO
} from '@/api/support'
import { HttpError } from '@/api/http'

/**
 * 客服工单台（平台侧）。
 *
 * 内部备注是这个页面存在的关键理由之一：
 *   客服之间需要交接"这个客户很急，先安抚"之类的话，这些话不能让客户看到。
 *   后端用 is_internal 过滤，前端在列表里也要用醒目样式区分，避免误发。
 */
const loading = ref(false)
const replying = ref(false)
const assigning = ref(false)
const rows = ref<Array<TicketVO & { tenantId?: string }>>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ tenantId?: string; status?: string; category?: string }>({})

const drawerVisible = ref(false)
const detail = ref<(TicketVO & { tenantId?: string }) | null>(null)
const replyContent = ref('')
const internal = ref(false)

const assignVisible = ref(false)
const assigneeId = ref('')

async function load() {
  // 平台侧工单是跨租户数据，后端要求显式 X-Tenant-Id；
  // 没填租户时直接空态，避免首屏弹一条"缺少租户上下文"的错误。
  if (!query.tenantId) {
    rows.value = []
    total.value = 0
    loading.value = false
    return
  }
  loading.value = true
  try {
    const result = await supportApi.platformTickets({
      tenantId: query.tenantId,
      status: query.status || undefined,
      category: query.category || undefined,
      page: page.value,
      size: size.value
    })
    rows.value = result.items as Array<TicketVO & { tenantId?: string }>
    total.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  void load()
}

async function open(row: TicketVO) {
  drawerVisible.value = true
  replyContent.value = ''
  internal.value = false
  try {
    detail.value = (await supportApi.ticketDetail(row.id)) as TicketVO & { tenantId?: string }
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function sendReply() {
  if (!detail.value || !replyContent.value.trim()) return
  replying.value = true
  try {
    await supportApi.staffReply(detail.value.id, replyContent.value.trim(), internal.value)
    replyContent.value = ''
    detail.value = (await supportApi.ticketDetail(detail.value.id)) as TicketVO & { tenantId?: string }
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    replying.value = false
  }
}

function openAssign() {
  assigneeId.value = ''
  assignVisible.value = true
}

async function doAssign() {
  if (!detail.value || !assigneeId.value.trim()) {
    ElMessage.warning('请填写客服 ID')
    return
  }
  assigning.value = true
  try {
    await supportApi.assignTicket(detail.value.id, assigneeId.value.trim())
    ElMessage.success('已分派')
    assignVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    assigning.value = false
  }
}

async function resolve() {
  if (!detail.value) return
  try {
    await supportApi.resolveTicket(detail.value.id)
    ElMessage.success('已标记解决')
    detail.value = (await supportApi.ticketDetail(detail.value.id)) as TicketVO & { tenantId?: string }
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

onMounted(load)
</script>

<style scoped>
.ticket-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}
.eyebrow {
  font-size: 11px;
  letter-spacing: 0.12em;
  color: var(--tc-text-muted);
}
.page-head h1 {
  margin: 4px 0 6px;
  font-size: 20px;
  color: var(--tc-text);
}
.page-head p {
  margin: 0;
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.muted {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.d-title {
  margin: 0 0 8px;
  font-size: 16px;
  color: var(--tc-text);
}
.d-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}
.origin {
  background: var(--tc-bg);
  margin-bottom: 14px;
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
.reply.internal {
  border-left-color: var(--tc-warning);
  background: rgba(217, 119, 6, 0.05);
}
.r-top {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}
.reply-box {
  margin-top: 18px;
}
.reply-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}
.reply-actions .right {
  display: flex;
  gap: 8px;
}
</style>
