<template>
  <div class="ticket-page">
    <div class="page-head">
      <div>
        <h1>客服工单台</h1>
        <p>跨租户接单、回复、解决与关闭；工单关闭即归档，不会删除历史沟通记录。</p>
      </div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input v-model="query.tenantId" placeholder="按租户 ID 筛选" clearable style="width: 160px" @change="reload" />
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
        <el-table-column label="处理人" width="100">
          <template #default="{ row }">{{ row.assigneeId ? assigneeName(row.assigneeId) : '未分派' }}</template>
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
            <span class="muted">关闭后工单归档，客户仍可查看历史回复</span>
            <div class="right">
              <el-button size="small" @click="openAssign">分派</el-button>
              <el-button size="small" :disabled="detail.status === 'CLOSED'" @click="resolve">标记已解决</el-button>
              <el-button size="small" type="danger" plain :disabled="detail.status === 'CLOSED'" @click="closeTicket">关闭工单</el-button>
              <el-button size="small" type="primary" :loading="replying" @click="sendReply">发送</el-button>
            </div>
          </div>
        </div>
      </template>
    </el-drawer>

    <el-dialog v-model="assignVisible" title="分派工单" width="380px">
      <el-form label-width="80px">
        <el-form-item label="客服">
          <el-select v-model="assigneeId" placeholder="选择客服" style="width: 100%">
            <el-option v-for="staff in staffOptions" :key="staff.id" :label="staff.realName || staff.username" :value="staff.id" />
          </el-select>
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
import { ElMessage, ElMessageBox } from 'element-plus'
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

const assignVisible = ref(false)
const assigneeId = ref('')
const staffOptions = ref<Array<{ id: string; username: string; realName?: string }>>([])

async function loadStaffOptions() {
  try {
    staffOptions.value = await supportApi.staffOptions()
  } catch {
    // 分派只是可选操作，客服账号列表失败不影响主流程
  }
}

function assigneeName(id?: string) {
  if (!id) return '未分派'
  const staff = staffOptions.value.find((item) => String(item.id) === String(id))
  return staff ? (staff.realName || staff.username) : `#${id}`
}

async function load() {
  // 平台客服台默认拉全租户工单；租户 ID 只是可选筛选条件，
  // 没填也能看到列表（后端平台账号不强制租户头）。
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
    await supportApi.staffReply(detail.value.id, replyContent.value.trim(), false)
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
  assigneeId.value = detail.value?.assigneeId || ''
  assignVisible.value = true
}

async function doAssign() {
  if (!detail.value || !assigneeId.value) {
    ElMessage.warning('请选择客服')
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

async function closeTicket() {
  if (!detail.value || detail.value.status === 'CLOSED') return
  try {
    await ElMessageBox.confirm('关闭后工单归档，不能再继续处理。确认关闭？', '关闭工单', {
      type: 'warning',
      confirmButtonText: '关闭工单',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await supportApi.closeTicket(detail.value.id)
    ElMessage.success('工单已关闭')
    detail.value = (await supportApi.ticketDetail(detail.value.id)) as TicketVO & { tenantId?: string }
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

onMounted(() => {
  void load()
  void loadStaffOptions()
})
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
  display: none;
}
.page-head h1 {
  margin: 0 0 7px;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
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
  font-family: var(--tc-font-figure);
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
