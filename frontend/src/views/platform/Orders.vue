<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>订单管理</h2>
        <p>查看全部租户套餐订单与支付状态</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="card card-pad">
      <div class="flex-between" style="margin-bottom: 14px">
        <div class="flex-center">
          <el-input v-model="query.keyword" placeholder="搜索订单号 / 套餐" clearable style="width: 260px" @keyup.enter="search" />
          <el-select v-model="query.status" placeholder="订单状态" clearable style="width: 150px" @change="search">
            <el-option label="待支付" value="CREATED" />
            <el-option label="已支付" value="PAID" />
            <el-option label="已开通" value="ACTIVE" />
            <el-option label="退款中" value="REFUNDING" />
            <el-option label="已退款" value="REFUNDED" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
          <el-button @click="search">查询</el-button>
        </div>
        <span class="tiny muted">共 {{ total }} 笔订单</span>
      </div>
      <el-table v-loading="loading" :data="rows" style="width: 100%">
        <el-table-column prop="orderNo" label="订单号" min-width="190" />
        <el-table-column prop="tenantName" label="租户" min-width="160" />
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
        <el-table-column prop="paidAt" label="支付时间" width="170">
          <template #default="{ row }">{{ row.paidAt || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="订单详情" size="420px">
      <div v-if="detail" class="stack">
        <div class="detail-title">{{ detail.orderNo }}</div>
        <div class="detail-grid">
          <div class="detail-item"><span>租户</span><b>{{ detail.tenantName || '-' }}</b></div>
          <div class="detail-item"><span>套餐</span><b>{{ detail.packageName || '-' }}</b></div>
          <div class="detail-item"><span>计费周期</span><b>{{ detail.billingCycle === 'YEAR' ? '年付' : '月付' }}</b></div>
          <div class="detail-item"><span>金额</span><b>¥ {{ Number(detail.amount || 0).toLocaleString() }}</b></div>
          <div class="detail-item"><span>状态</span><StatusTag type="order" :status="detail.status" /></div>
          <div class="detail-item"><span>创建时间</span><b>{{ detail.createdAt }}</b></div>
          <div class="detail-item"><span>支付时间</span><b>{{ detail.paidAt || '-' }}</b></div>
          <div class="detail-item"><span>开通时间</span><b>{{ detail.activatedAt || '-' }}</b></div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { platformApi } from '@/api'
import StatusTag from '@/components/StatusTag.vue'

const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const detailVisible = ref(false)
const detail = ref<any>(null)
const query = reactive({ keyword: '', status: '', page: 1, size: 10 })

const load = async () => {
  loading.value = true
  try {
    const data = await platformApi.orders(query)
    rows.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const search = () => {
  query.page = 1
  load()
}

const openDetail = (row: any) => {
  detail.value = row
  detailVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
.detail-title {
  font-size: 18px;
  font-weight: 750;
  word-break: break-all;
}
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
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
  word-break: break-all;
}
</style>
