<template>
  <div class="billing-home">
    <header class="page-head">
      <div>
        <h1>套餐与账单</h1>
        <p class="sub">当前权益、续费、订单与发票都在这里</p>
      </div>
    </header>

    <!-- 当前权益：客户进账单页最想知道"我现在是什么套餐、还剩多久" -->
    <el-card shadow="never" class="sub-card">
      <div class="sub-head">
        <div class="left">
          <div class="plan-line">
            <span class="plan-name">{{ current ? planLabel : '尚未订阅' }}</span>
            <el-tag v-if="current" size="small" :type="expireTag.type">{{ expireTag.label }}</el-tag>
            <el-tag v-else size="small" type="info">免费版</el-tag>
          </div>
          <div class="period">
            <template v-if="current">
              服务期 {{ current.periodStart }} 至 {{ current.periodEnd }}
            </template>
            <template v-else>订阅后可解锁席位、项目数与团队审计</template>
          </div>
        </div>
        <div class="right">
          <el-button type="primary" @click="activeTab = 'plans'">
            {{ current ? '续费 / 升级' : '选择套餐' }}
          </el-button>
        </div>
      </div>

      <el-descriptions v-if="current" :column="4" border size="small" class="sub-desc">
        <el-descriptions-item label="席位上限">{{ current.seatLimit }}</el-descriptions-item>
        <el-descriptions-item label="项目上限">{{ current.projectLimit < 0 ? '不限' : current.projectLimit }}</el-descriptions-item>
        <el-descriptions-item label="套餐版本">v{{ current.planVersion }}</el-descriptions-item>
        <el-descriptions-item label="来源订单">{{ current.sourceOrderNo || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-tabs v-model="activeTab" class="tabs">
      <el-tab-pane label="套餐与价格" name="plans">
        <PlanSection :current-code="current?.planCode" @ordered="onOrdered" />
      </el-tab-pane>
      <el-tab-pane label="我的订单" name="orders">
        <OrderSection ref="orderRef" />
      </el-tab-pane>
      <el-tab-pane label="退款" name="refunds">
        <RefundSection ref="refundRef" />
      </el-tab-pane>
      <el-tab-pane label="发票" name="invoices">
        <InvoiceSection />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { PlanVO, SubscriptionVO } from '@/types/billing'
import PlanSection from './PlanSection.vue'
import OrderSection from './OrderSection.vue'
import RefundSection from './RefundSection.vue'
import InvoiceSection from './InvoiceSection.vue'

/**
 * 账单页：一家一条主线——先看当前权益，再决定续费/退款/开票。
 *
 * 四个 Tab 各自独立拉数据，进页面只请求权益（1 个请求），
 * 避免"一进账单页就打 4 个列表接口"。
 */
const activeTab = ref('plans')
const current = ref<SubscriptionVO | null>(null)
const plans = ref<PlanVO[]>([])
const orderRef = ref<InstanceType<typeof OrderSection>>()
const refundRef = ref<InstanceType<typeof RefundSection>>()

// 套餐名从在售列表里反查：权益快照只存 plan_code，名称属于展示层
const planLabel = computed(() => {
  const code = current.value?.planCode
  const hit = plans.value.find((p) => p.planCode === code)
  return hit ? hit.planName : code || '已订阅'
})

// 到期提醒：≤7 天标红、≤30 天标黄，其余正常
const expireTag = computed(() => {
  const days = current.value?.daysToExpire
  if (days === undefined || days === null) return { label: '生效中', type: 'success' as const }
  if (days < 0) return { label: `已过期 ${-days} 天`, type: 'danger' as const }
  if (days <= 7) return { label: `${days} 天后到期`, type: 'danger' as const }
  if (days <= 30) return { label: `${days} 天后到期`, type: 'warning' as const }
  return { label: `剩余 ${days} 天`, type: 'success' as const }
})

async function load() {
  try {
    const [sub, planList] = await Promise.all([
      billingApi.subscription(),
      billingApi.plans()
    ])
    // 后端未订阅时返回空串（Spring 对 null 的默认处理），这里统一成 null
    current.value = sub && typeof sub === 'object' ? sub : null
    plans.value = planList || []
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  }
}

// 下单成功后：刷新权益，并跳到订单列表让用户看到"待支付"
async function onOrdered() {
  await load()
  activeTab.value = 'orders'
  await orderRef.value?.reload()
  ElMessage.success('订单已创建，请完成支付')
}

onMounted(load)

// 子组件切换 Tab 后需要主动刷新
defineExpose({ load, refundRef })
</script>

<style scoped>
.billing-home {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.sub-card {
  background: var(--tc-surface-2);
}
.sub-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}
.plan-line {
  display: flex;
  align-items: center;
  gap: 10px;
}
.plan-name {
  font-size: 20px;
  font-weight: 700;
  color: var(--tc-text);
}
.period {
  margin-top: 6px;
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.sub-desc {
  margin-top: 16px;
}
.tabs :deep(.el-tabs__header) {
  margin-bottom: 12px;
}
</style>
