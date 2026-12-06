<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>套餐账单</h2>
        <p>选择套餐、模拟支付开通，管理订单与退款</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="grid-2">
      <div class="card card-pad">
        <div class="card-title">
          <span>当前订阅</span>
          <StatusTag v-if="subscription" type="subscription" :status="subscription.status" />
        </div>
        <div v-if="subscription" class="sub-card">
          <div class="sub-name">{{ subscription.packageName || (subscription.status === 'TRIAL' ? '试用版' : '已开通套餐') }}</div>
          <div class="tiny muted">{{ subscription.startAt }} ~ {{ subscription.endAt }}</div>
          <div class="sub-limits">
            <div><span>{{ subscription.seatLimit }}</span><em>成员上限</em></div>
            <div><span>{{ subscription.projectLimit }}</span><em>项目上限</em></div>
          </div>
        </div>
        <el-empty v-else description="暂无订阅" :image-size="70" />
      </div>

      <div class="card card-pad">
        <div class="card-title">
          <span>租户信息</span>
          <span class="tiny muted">{{ tenant.code }}</span>
        </div>
        <div class="detail-grid">
          <div class="detail-item"><span>企业名称</span><b>{{ tenant.name || '-' }}</b></div>
          <div class="detail-item"><span>联系人</span><b>{{ tenant.contactName || '-' }}</b></div>
          <div class="detail-item"><span>成员数量</span><b>{{ tenantInfo.memberCount || 0 }} / {{ tenant.seatLimit }}</b></div>
          <div class="detail-item"><span>项目数量</span><b>{{ tenantInfo.projectCount || 0 }} / {{ tenant.projectLimit }}</b></div>
        </div>
      </div>
    </div>

    <div class="card card-pad">
      <div class="card-title">
        <span>可购买套餐</span>
        <span class="tiny muted">模拟支付，开通即生效</span>
      </div>
      <div class="package-grid">
        <div v-for="pkg in packages" :key="pkg.id" class="package-card">
          <div class="flex-between">
            <div class="pkg-name">{{ pkg.name }}</div>
            <el-tag size="small" effect="plain">{{ pkg.code }}</el-tag>
          </div>
          <div class="pkg-price">
            ¥ {{ Number(pkg.priceMonth || 0).toLocaleString() }}<span class="tiny muted"> / 月</span>
          </div>
          <div class="tiny muted">年付 ¥ {{ Number(pkg.priceYear || 0).toLocaleString() }}</div>
          <div class="pkg-desc">{{ pkg.description || '暂无套餐说明' }}</div>
          <div class="pkg-limits tiny">
            <span>{{ pkg.seatLimit }} 成员</span>
            <span>{{ pkg.projectLimit }} 项目</span>
            <span>{{ formatStorage(pkg.storageLimitMb) }}</span>
          </div>
          <div class="pkg-actions">
            <el-button size="small" @click="purchase(pkg, 'MONTH')">购买月付</el-button>
            <el-button size="small" type="primary" @click="purchase(pkg, 'YEAR')">购买年付</el-button>
          </div>
        </div>
      </div>
    </div>

    <div class="card card-pad">
      <div class="card-title">
        <span>我的订单</span>
        <span class="tiny muted">共 {{ orders.length }} 笔</span>
      </div>
      <el-table v-loading="loading" :data="orders" style="width: 100%">
        <el-table-column prop="orderNo" label="订单号" min-width="190" />
        <el-table-column prop="packageName" label="套餐" width="120" />
        <el-table-column label="周期" width="90">
          <template #default="{ row }">{{ row.billingCycle === 'YEAR' ? '年付' : '月付' }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">¥ {{ Number(row.amount || 0).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><StatusTag type="order" :status="row.status" /></template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column prop="paidAt" label="支付时间" width="170">
          <template #default="{ row }">{{ row.paidAt || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'CREATED'" link type="primary" @click="pay(row)">去支付</el-button>
            <el-button v-if="row.status === 'PAID' || row.status === 'ACTIVE'" link type="danger" @click="refund(row)">申请退款</el-button>
            <span v-if="!['CREATED', 'PAID', 'ACTIVE'].includes(row.status)" class="tiny muted">已处理</span>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !orders.length" description="暂无订单" :image-size="70" />
    </div>

    <div class="card card-pad">
      <div class="card-title">
        <span>退款记录</span>
        <span class="tiny muted">退款需平台审核</span>
      </div>
      <el-table :data="refunds" style="width: 100%">
        <el-table-column prop="refundNo" label="退款单号" min-width="190" />
        <el-table-column prop="orderNo" label="关联订单" min-width="190" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">¥ {{ Number(row.amount || 0).toLocaleString() }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }"><StatusTag type="refund" :status="row.status" /></template>
        </el-table-column>
        <el-table-column prop="auditRemark" label="审核意见" min-width="150">
          <template #default="{ row }">{{ row.auditRemark || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="申请时间" width="170" />
      </el-table>
      <el-empty v-if="!refunds.length" description="暂无退款记录" :image-size="70" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tenantApi } from '@/api'
import StatusTag from '@/components/StatusTag.vue'

const packages = ref<any[]>([])
const subscription = ref<any>(null)
const orders = ref<any[]>([])
const refunds = ref<any[]>([])
const tenantInfo = ref<any>({})
const tenant = ref<any>({})
const loading = ref(false)

const formatStorage = (mb: number) => {
  if (!mb) return '-'
  return mb >= 1024 ? `${(mb / 1024).toFixed(1)} GB` : `${mb} MB`
}

const load = async () => {
  loading.value = true
  try {
    const [pkgData, subData, orderData, refundData, currentData] = await Promise.all([
      tenantApi.billingPackages(),
      tenantApi.billingSubscription(),
      tenantApi.billingOrders(),
      tenantApi.billingRefunds(),
      tenantApi.current()
    ])
    packages.value = pkgData
    subscription.value = subData
    orders.value = orderData
    refunds.value = refundData
    tenantInfo.value = currentData
    tenant.value = currentData.tenant || {}
  } finally {
    loading.value = false
  }
}

const purchase = async (pkg: any, cycle: 'MONTH' | 'YEAR') => {
  const amount = cycle === 'YEAR' ? pkg.priceYear : pkg.priceMonth
  await ElMessageBox.confirm(
    `确认购买「${pkg.name}」${cycle === 'YEAR' ? '年付' : '月付'}，金额 ¥ ${Number(amount || 0).toLocaleString()}？`,
    '创建订单',
    { type: 'info' }
  )
  const order = await tenantApi.createOrder({ packageId: pkg.id, billingCycle: cycle })
  const payNow = await ElMessageBox.confirm('订单已创建，是否立即使用模拟支付完成付款？', '模拟支付', {
    type: 'success',
    confirmButtonText: '立即支付',
    cancelButtonText: '稍后支付'
  }).catch(() => false)
  if (payNow) {
    await tenantApi.payOrder(order.id)
    ElMessage.success('支付成功，套餐已开通')
  } else {
    ElMessage.success('订单已创建，可在订单列表继续支付')
  }
  await load()
}

const pay = async (row: any) => {
  await ElMessageBox.confirm(`确认支付订单「${row.orderNo}」金额 ¥ ${Number(row.amount || 0).toLocaleString()}？`, '模拟支付', { type: 'info' })
  await tenantApi.payOrder(row.id)
  ElMessage.success('支付成功，套餐已开通')
  await load()
}

const refund = async (row: any) => {
  const result = await ElMessageBox.prompt('请填写退款原因', '申请退款', {
    inputPlaceholder: '例如：套餐调整，需要退款',
    inputValidator: (value) => (value && value.trim() ? true : '请填写退款原因')
  }).catch(() => null)
  if (!result) return
  await tenantApi.createRefund({ orderId: row.id, reason: result.value })
  ElMessage.success('退款申请已提交，等待平台审核')
  await load()
}

onMounted(load)
</script>

<style scoped>
.sub-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.sub-name {
  font-size: 20px;
  font-weight: 750;
}
.sub-limits {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.sub-limits div {
  background: #f8fafc;
  border-radius: 10px;
  padding: 12px;
  text-align: center;
}
.sub-limits span {
  display: block;
  font-size: 20px;
  font-weight: 750;
}
.sub-limits em {
  font-style: normal;
  font-size: 12px;
  color: var(--app-muted);
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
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
.package-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}
.package-card {
  border: 1px solid var(--app-border);
  border-radius: 14px;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.pkg-name {
  font-size: 15px;
  font-weight: 700;
}
.pkg-price {
  font-size: 22px;
  font-weight: 750;
  letter-spacing: -0.02em;
}
.pkg-desc {
  font-size: 12px;
  color: var(--app-muted);
  line-height: 1.6;
  min-height: 38px;
}
.pkg-limits {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.pkg-limits span {
  background: #f1f5f9;
  border-radius: 6px;
  padding: 3px 8px;
  color: #475569;
}
.pkg-actions {
  display: flex;
  gap: 8px;
  justify-content: flex-end;
  margin-top: 4px;
}
@media (max-width: 1200px) {
  .package-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 700px) {
  .package-grid {
    grid-template-columns: 1fr;
  }
}
</style>
