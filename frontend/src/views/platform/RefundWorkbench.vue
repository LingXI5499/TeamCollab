<template>
  <div class="refund-workbench">
    <div class="page-head">
      <div>
        <div class="eyebrow">REFUND WORKBENCH</div>
        <h1>退款工作台</h1>
        <p>客服初审核事实，超管终审定金额；初审人与终审人必须是两个人，系统与数据库双重拦截。</p>
      </div>
      <div class="page-actions">
        <el-tag type="info">共 {{ total }} 条</el-tag>
        <el-button @click="reload">刷新</el-button>
      </div>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-input
          v-model="query.tenantId"
          placeholder="租户 ID（可选）"
          clearable
          style="width: 160px"
          @change="reload"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="reload">
          <el-option label="待初审" value="APPLIED" />
          <el-option label="待终审" value="REVIEWING" />
          <el-option label="已退款" value="REFUNDED" />
          <el-option label="已驳回" value="REJECTED" />
        </el-select>
        <div class="spacer" />
        <span class="hint">红冲：终审通过且订单已开票时，系统会自动红冲发票再退款</span>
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
        <el-table-column label="退款单号" min-width="180">
          <template #default="{ row }">
            <el-button link type="primary" class="mono" @click="openDetail(row)">{{ row.refundNo }}</el-button>
          </template>
        </el-table-column>
        <el-table-column label="原订单" min-width="180">
          <template #default="{ row }"><span class="mono">{{ row.orderNo }}</span></template>
        </el-table-column>
        <el-table-column label="应退" width="110" align="right">
          <template #default="{ row }">
            <span class="amount">¥{{ money(row.refundAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="已用扣减" width="110" align="right">
          <template #default="{ row }">¥{{ money(row.usedAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="refundStatus(row.status).type">
              {{ refundStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请人" width="110">
          <template #default="{ row }">
            {{ row.applicantType === 'PLATFORM_ADMIN' ? '客服代申请' : '客户申请' }}
          </template>
        </el-table-column>
        <el-table-column label="申请时间" min-width="160">
          <template #default="{ row }">{{ row.appliedTime?.slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'APPLIED'">
              <el-button link type="primary" @click="openReview(row)">初审</el-button>
            </template>
            <template v-else-if="row.status === 'REVIEWING'">
              <el-tooltip
                v-if="isSameOperator(row)"
                content="初审人不能终审：这是职责分离的硬约束"
                placement="top"
              >
                <span class="disabled-action">终审</span>
              </el-tooltip>
              <el-button v-else link type="primary" @click="openApprove(row)">终审</el-button>
            </template>
            <el-button link @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </AppTable>
    </el-card>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" :title="detail?.refundNo || '退款详情'" size="500px">
      <template v-if="detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="退款单号">{{ detail.refundNo }}</el-descriptions-item>
          <el-descriptions-item label="原订单">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="refundStatus(detail.status).type">
              {{ refundStatus(detail.status).label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="应退金额">
            <b class="amount">¥{{ money(detail.refundAmount) }}</b>
          </el-descriptions-item>
          <el-descriptions-item label="已用扣减">¥{{ money(detail.usedAmount) }}</el-descriptions-item>
          <el-descriptions-item label="折扣扣回">¥{{ money(detail.discountBack) }}</el-descriptions-item>
          <el-descriptions-item label="券抵扣（不退）">¥{{ money(detail.couponAmount) }}</el-descriptions-item>
          <el-descriptions-item label="退款方式">
            {{ detail.way === 'ORIGINAL' ? '原路退回' : '对公转账' }}
          </el-descriptions-item>
          <el-descriptions-item label="申请原因">{{ detail.reason }}</el-descriptions-item>
          <el-descriptions-item label="补充说明">{{ detail.note || '-' }}</el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ detail.appliedTime }}</el-descriptions-item>
          <el-descriptions-item label="初审时间">{{ detail.reviewedTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="终审时间">{{ detail.approvedTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="到账时间">{{ detail.refundedTime || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.rejectReason" label="驳回原因">
            {{ detail.rejectReason }}
          </el-descriptions-item>
        </el-descriptions>

        <el-alert
          type="warning"
          :closable="false"
          class="drawer-tip"
          title="金额口径"
          description="应退 = 实付 × 剩余天数 / 服务期总天数，上限为实付减去已退与在途金额；终审只能下调，不能上调。"
        />
      </template>
    </el-drawer>

    <!-- 初审 -->
    <el-dialog v-model="reviewVisible" title="客服初审" width="520px" :close-on-click-modal="false">
      <el-alert
        type="info"
        :closable="false"
        class="dialog-tip"
        title="初审只核事实，不改金额"
        description="确认订单真实支付、退款原因合理、凭证有效。通过后进入超管终审；驳回需写明原因，客户可见。"
      />
      <el-form label-width="90px">
        <el-form-item label="退款单">
          <span class="mono">{{ current?.refundNo }}</span>
        </el-form-item>
        <el-form-item label="应退金额">¥{{ money(current?.refundAmount) }}</el-form-item>
        <el-form-item label="结论">
          <el-radio-group v-model="reviewForm.approved">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="意见" :required="!reviewForm.approved">
          <el-input
            v-model="reviewForm.comment"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            :placeholder="reviewForm.approved ? '选填：核实情况说明' : '必填：驳回原因（客户可见）'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReview">提交初审</el-button>
      </template>
    </el-dialog>

    <!-- 终审 -->
    <el-dialog v-model="approveVisible" title="超管终审" width="560px" :close-on-click-modal="false">
      <el-alert
        type="warning"
        :closable="false"
        class="dialog-tip"
        title="终审即发起退款"
        description="通过后系统会先红冲已开具的发票，再按原路退回；金额只能下调，不能超过服务端算出的上限。"
      />
      <el-form label-width="100px">
        <el-form-item label="退款单">
          <span class="mono">{{ current?.refundNo }}</span>
        </el-form-item>
        <el-form-item label="应退上限">
          <b class="amount">¥{{ money(current?.refundAmount) }}</b>
        </el-form-item>
        <el-form-item label="结论">
          <el-radio-group v-model="approveForm.approved">
            <el-radio :value="true">通过并退款</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="approveForm.approved" label="实退金额">
          <el-input-number
            v-model="approveForm.amount"
            :min="0.01"
            :max="current?.refundAmount ?? 0"
            :precision="2"
            :step="10"
          />
          <span class="hint">低于上限时需在意见里说明（如已使用更多服务）</span>
        </el-form-item>
        <el-form-item label="意见" :required="!approveForm.approved">
          <el-input
            v-model="approveForm.comment"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            :placeholder="approveForm.approved ? '选填：终审依据' : '必填：驳回原因（客户可见）'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="submitting"
          @click="submitApprove"
        >
          {{ approveForm.approved ? '确认退款' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { HttpError } from '@/api/http'
import { platformApi } from '@/api/platform'
import { useUserStore } from '@/stores/user'
import type { RefundVO } from '@/types/billing'
import { money, refundStatus } from '@/utils/billingDict'

/**
 * 平台退款工作台（线 3 最关键的一页）。
 *
 * 业务约束在页面上的体现：
 * 1. 初审 ≠ 终审：同一人时直接给出提示并不显示操作按钮（后端 409 与数据库 CHECK 是兜底）
 * 2. 终审金额只能下调：el-input-number 的 max 绑服务端算出的应退上限
 * 3. 驳回必须填原因：客户在"我的退款"里能看到这段文字
 */
const userStore = useUserStore()

const loading = ref(false)
const rows = ref<RefundVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const query = reactive<{ tenantId?: string; status?: string }>({})

const detailVisible = ref(false)
const detail = ref<RefundVO | null>(null)

const reviewVisible = ref(false)
const approveVisible = ref(false)
const submitting = ref(false)
const current = ref<RefundVO | null>(null)

const reviewForm = reactive<{ approved: boolean; comment: string }>({ approved: true, comment: '' })
const approveForm = reactive<{ approved: boolean; amount: number; comment: string }>({
  approved: true,
  amount: 0,
  comment: ''
})

const currentOperatorId = computed(() => userStore.user?.id || '')

async function load() {
  loading.value = true
  try {
    const result = await platformApi.refunds({
      tenantId: query.tenantId || undefined,
      status: query.status || undefined,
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

function reload() {
  page.value = 1
  void load()
}

async function openDetail(row: RefundVO) {
  detailVisible.value = true
  detail.value = row
  try {
    detail.value = await platformApi.refundDetail(row.refundNo)
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

// 初审人不能终审：前端先拦一次，避免点了才报错
function isSameOperator(row: RefundVO): boolean {
  return !!row.reviewerId && row.reviewerId === currentOperatorId.value
}

function openReview(row: RefundVO) {
  current.value = row
  reviewForm.approved = true
  reviewForm.comment = ''
  reviewVisible.value = true
}

function openApprove(row: RefundVO) {
  current.value = row
  approveForm.approved = true
  approveForm.amount = Number(row.refundAmount)
  approveForm.comment = ''
  approveVisible.value = true
}

async function submitReview() {
  if (!current.value) return
  if (!reviewForm.approved && !reviewForm.comment.trim()) {
    ElMessage.warning('驳回必须填写原因，客户可见')
    return
  }
  submitting.value = true
  try {
    await platformApi.review(current.value.refundNo, reviewForm.approved, reviewForm.comment || undefined)
    ElMessage.success(reviewForm.approved ? '初审通过，等待超管终审' : '已驳回')
    reviewVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

async function submitApprove() {
  if (!current.value) return
  if (!approveForm.approved && !approveForm.comment.trim()) {
    ElMessage.warning('驳回必须填写原因，客户可见')
    return
  }
  if (approveForm.approved) {
    // 退款是不可逆动作，必须二次确认
    try {
      await ElMessageBox.confirm(
        `确认退款 ¥${money(approveForm.amount)}？此操作不可撤销，将发起渠道退款并回收客户权益。`,
        '确认退款',
        { type: 'warning', confirmButtonText: '确认退款' }
      )
    } catch {
      return
    }
  }

  submitting.value = true
  try {
    await platformApi.approve(
      current.value.refundNo,
      approveForm.approved,
      approveForm.approved ? approveForm.amount : undefined,
      approveForm.comment || undefined
    )
    ElMessage.success(approveForm.approved ? '退款已完成' : '已驳回')
    approveVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

onMounted(load)

// 保留给后续"按租户钻取"用：把租户 ID 填入筛选并刷新
function filterByTenant(tenantId: string) {
  query.tenantId = tenantId
  reload()
}

defineExpose({ filterByTenant })
</script>

<style scoped>
.refund-workbench {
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
.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}
.spacer {
  flex: 1;
}
.hint {
  font-size: 12px;
  color: var(--tc-text-muted);
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
}
.amount {
  font-weight: 700;
  color: var(--tc-primary);
}
.disabled-action {
  color: var(--tc-text-muted);
  font-size: 13px;
  cursor: not-allowed;
  margin-right: 10px;
}
.drawer-tip {
  margin-top: 16px;
}
.dialog-tip {
  margin-bottom: 16px;
}
</style>
