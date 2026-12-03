<template>
  <div class="order-page">
    <header class="page-head">
      <div>
        <h1>订单</h1>
        <p class="sub">当前套餐与历史订单；待支付订单可在详情中立即支付。</p>
      </div>
      <div class="head-actions">
        <el-button v-if="isOwner" type="primary" :loading="creating" @click="createAndPay">
          {{ current ? '续费 1 个月 · ¥200' : '立即开通 · ¥200' }}
        </el-button>
        <el-button @click="router.push('/support')">订单咨询</el-button>
      </div>
    </header>

    <section class="plan-band">
      <div class="plan-main">
        <span class="label">当前套餐</span>
        <div class="plan-line">
          <strong>{{ planName }}</strong>
          <el-tag size="small" :type="expiryTag.type">{{ expiryTag.label }}</el-tag>
        </div>
        <p v-if="current" class="period">服务期 {{ current.periodStart }} 至 {{ current.periodEnd }}</p>
        <p v-else class="period">当前为免费版；席位或套餐调整请联系平台。</p>
      </div>
      <div v-if="current" class="plan-facts">
        <div><span>席位上限</span><b class="fig">{{ current.seatLimit }}</b></div>
        <div><span>项目上限</span><b class="fig">{{ current.projectLimit < 0 ? '不限' : current.projectLimit }}</b></div>
        <div><span>套餐版本</span><b class="fig">v{{ current.planVersion }}</b></div>
      </div>
    </section>

    <section class="panel">
      <div class="toolbar">
        <el-select v-model="status" placeholder="全部状态" clearable style="width: 128px" @change="reload">
          <el-option label="待支付" value="PENDING" />
          <el-option label="已支付" value="PAID" />
          <el-option label="已生效" value="EFFECTIVE" />
          <el-option label="已关闭" value="CLOSED" />
          <el-option label="已退款" value="REFUNDED" />
        </el-select>
        <span class="toolbar-note"><b class="fig">{{ total }}</b> 笔订单</span>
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
        <el-table-column label="订单号" min-width="184">
          <template #default="{ row }">
            <span class="mono order-no">{{ row.orderNo }}</span>
            <span class="order-time">{{ timeText(row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="56">
          <template #default="{ row }">{{ orderTypeLabel(row.orderType) }}</template>
        </el-table-column>
        <el-table-column label="套餐 / 周期" min-width="170">
          <template #default="{ row }">
            <span class="plan-code">{{ row.planCode }}</span>
            <span class="plan-meta">{{ row.billingMonths }} 个月 · {{ row.seatCount }} 席</span>
          </template>
        </el-table-column>
        <el-table-column label="应付" width="108" align="right">
          <template #default="{ row }"><span class="amount">¥{{ money(row.payableAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="88">
          <template #default="{ row }">
            <el-tag size="small" :type="orderStatus(row.status).type">
              {{ orderStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="isOwner && row.status === 'PENDING'"
              link
              type="success"
              :loading="payingNo === row.orderNo"
              @click="pay(row)"
            >
              支付
            </el-button>
          </template>
        </el-table-column>
      </AppTable>
    </section>

    <OrderDetailDrawer v-model="detailVisible" :order="detail" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import OrderDetailDrawer from '@/components/OrderDetailDrawer.vue'
import { billingApi } from '@/api/billing'
import type { OrderVO, PlanVO, SubscriptionVO } from '@/types/billing'
import { HttpError } from '@/api/http'
import { money, orderStatus, orderTypeLabel } from '@/utils/billingDict'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

/**
 * 团队订单页：BOSS 可开通/续费/支付，成员只读。
 * MVP 固定 TEAM 套餐 ¥200 / 1 个月 / 20 席，金额与席位由后端固定。
 */
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const isOwner = computed(() => ['OWNER', 'TENANT_OWNER'].includes(userStore.teamRole))
const creating = ref(false)
const payingNo = ref('')
const loading = ref(false)
const rows = ref<OrderVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref('')
const current = ref<SubscriptionVO | null>(null)
const plans = ref<PlanVO[]>([])

const detailVisible = ref(false)
const detail = ref<OrderVO | null>(null)

const planName = computed(() => {
  if (!current.value) return '免费版'
  return plans.value.find((plan) => plan.planCode === current.value?.planCode)?.planName || current.value.planCode
})

const expiryTag = computed(() => {
  const days = current.value?.daysToExpire
  if (days === undefined || days === null) return { label: '生效中', type: 'success' as const }
  if (days < 0) return { label: `已过期 ${-days} 天`, type: 'danger' as const }
  if (days <= 30) return { label: `${days} 天后到期`, type: 'warning' as const }
  return { label: `剩余 ${days} 天`, type: 'success' as const }
})

async function load() {
  loading.value = true
  try {
    const result = await billingApi.orders({
      status: status.value || undefined,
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

async function loadContext() {
  try {
    const [subscription, planList] = await Promise.all([billingApi.subscription(), billingApi.plans()])
    current.value = subscription && typeof subscription === 'object' ? subscription : null
    plans.value = planList || []
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

async function createAndPay() {
  creating.value = true
  try {
    const order = await billingApi.createOrder({ idempotencyKey: crypto.randomUUID() })
    await billingApi.payOrder(order.orderNo)
    ElMessage.success('支付成功，套餐已生效')
    await userStore.fetchProfile()
    await permissionStore.load()
    await Promise.all([loadContext(), load()])
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    creating.value = false
  }
}

async function pay(row: OrderVO) {
  payingNo.value = row.orderNo
  try {
    await billingApi.payOrder(row.orderNo)
    ElMessage.success('支付成功，套餐已生效')
    await userStore.fetchProfile()
    await permissionStore.load()
    await Promise.all([loadContext(), load()])
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    payingNo.value = ''
  }
}

function reload() {
  page.value = 1
  void load()
}

function openDetail(row: OrderVO) {
  detail.value = row
  detailVisible.value = true
}

function timeText(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

onMounted(() => {
  void loadContext()
  void load()
})
</script>

<style scoped>
.order-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.page-head h1 {
  margin: 0;
  color: var(--tc-text);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.02em;
}
.sub {
  margin: 7px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}
.head-actions {
  padding-top: 2px;
}
.plan-band {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  padding: 20px 22px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.label {
  color: var(--tc-text-muted);
  font-size: 11.5px;
}
.plan-line {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
}
.plan-line strong {
  color: var(--tc-text);
  font-size: 22px;
  font-weight: 600;
  letter-spacing: -0.02em;
}
.period {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
}
.plan-facts {
  display: flex;
  align-items: flex-end;
  gap: 28px;
}
.plan-facts div {
  min-width: 64px;
  padding-left: 18px;
  border-left: 1px solid var(--tc-border);
}
.plan-facts span {
  display: block;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.plan-facts b {
  display: block;
  margin-top: 4px;
  color: var(--tc-text);
  font-size: 17px;
  font-weight: 600;
}
.panel {
  padding: 0 18px 16px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 0;
  border-bottom: 1px solid var(--tc-border);
}
.toolbar-note {
  margin-left: auto;
  color: var(--tc-text-muted);
  font-size: 11.5px;
}
.toolbar-note b {
  margin-right: 3px;
  color: var(--tc-text);
  font-size: 15px;
  font-weight: 600;
}
.mono {
  font-family: var(--tc-font-figure);
  font-size: 12px;
}
.order-no {
  display: block;
  color: var(--tc-text);
  font-weight: 500;
}
.order-time {
  display: block;
  margin-top: 3px;
  color: var(--tc-text-muted);
  font-size: 11px;
  font-weight: 400;
}
.plan-code {
  display: block;
  color: var(--tc-text);
  font-size: 12px;
  font-weight: 500;
}
.plan-meta {
  display: block;
  margin-top: 2px;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.amount {
  color: var(--tc-text);
  font-family: var(--tc-font-figure);
  font-size: 12.5px;
  font-weight: 600;
}
</style>

