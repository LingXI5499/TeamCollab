<template>
  <div class="support-home">
    <header class="page-head">
      <div>
        <h2>客服工单</h2>
        <p>提交问题、跟踪处理进度；客服回复后会在这里同步，问题解决后可关闭工单。</p>
      </div>
    </header>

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
      <el-table-column label="提交时间" min-width="160">
        <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openTicket(row)">查看</el-button>
        </template>
      </el-table-column>
    </AppTable>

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
          <div class="detail-title-row">
            <h3>{{ detail.title }}</h3>
            <el-button
              v-if="detail.status !== 'CLOSED'"
              size="small"
              type="danger"
              plain
              @click="closeTicket"
            >
              关闭工单
            </el-button>
          </div>
          <div class="meta">
            <el-tag size="small" :type="(TICKET_STATUS[detail.status] || TICKET_STATUS.OPEN).type">
              {{ (TICKET_STATUS[detail.status] || TICKET_STATUS.OPEN).label }}
            </el-tag>
            <span class="muted">{{ TICKET_CATEGORY[detail.category] || detail.category }}</span>
            <span class="muted">{{ formatDateTime(detail.createTime) }}</span>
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
              <span class="muted">{{ formatDateTime(reply.createTime) }}</span>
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { HttpError } from '@/api/http'
import {
  supportApi,
  TICKET_CATEGORY,
  TICKET_PRIORITY,
  TICKET_STATUS,
  type TicketVO
} from '@/api/support'

/**
 * 客服中心（租户侧）：只有 BOSS 能进入，提交问题、补回复、关闭自己的工单。
 * MVP 不提供只读授权、SLA、满意度等复杂工单能力。
 */
const loading = ref(false)

// 后端 LocalDateTime 序列化为 ISO 字符串，列表里只展示到分钟
function formatDateTime(value?: string) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}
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
  content: ''
})

const detailVisible = ref(false)
const detail = ref<TicketVO | null>(null)
const replyContent = ref('')
const replying = ref(false)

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
      content: form.content
    })
    ElMessage.success('工单已提交，客服会尽快响应')
    createVisible.value = false
    form.title = ''
    form.content = ''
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

async function closeTicket() {
  if (!detail.value || detail.value.status === 'CLOSED') return
  try {
    await ElMessageBox.confirm('关闭后工单归档，客服不能再继续处理。确认关闭？', '关闭工单', {
      type: 'warning',
      confirmButtonText: '关闭工单',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await supportApi.closeOwnTicket(detail.value.id)
    ElMessage.success('工单已关闭')
    detail.value = await supportApi.ticketDetail(detail.value.id)
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

onMounted(load)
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
  font-family: var(--tc-font-figure);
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
  margin: 0;
  font-size: 16px;
  color: var(--tc-text);
}
.detail-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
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
