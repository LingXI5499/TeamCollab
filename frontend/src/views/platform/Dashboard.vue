<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>平台数据看板</h2>
        <p>租户、套餐、订单与收入概览</p>
      </div>
      <el-button :loading="loading" @click="load">刷新数据</el-button>
    </div>

    <div class="grid-4">
      <StatCard label="租户总数" :value="stats.tenantTotal || 0" icon="OfficeBuilding" color="#2563eb" hint="全部企业租户" />
      <StatCard label="试用中" :value="stats.trialCount || 0" icon="Clock" color="#d97706" hint="7 天试用租户" />
      <StatCard label="正式开通" :value="stats.activeCount || 0" icon="CircleCheck" color="#16a34a" hint="已购买套餐" />
      <StatCard label="已过期" :value="stats.expiredCount || 0" icon="Warning" color="#dc2626" hint="需要续费" />
    </div>

    <div class="grid-2">
      <div class="card card-pad">
        <div class="card-title">
          <span>套餐分布</span>
          <span class="tiny muted">有效订阅</span>
        </div>
        <EChart :option="pieOption" height="280px" />
      </div>
      <div class="card card-pad">
        <div class="card-title">
          <span>收入概览</span>
          <span class="tiny muted">已支付订单</span>
        </div>
        <div class="revenue">
          <div>
            <div class="tiny muted">累计收入</div>
            <div class="revenue-value">¥ {{ Number(stats.revenue || 0).toLocaleString() }}</div>
          </div>
          <div>
            <div class="tiny muted">订单数</div>
            <div class="revenue-sub">{{ stats.orderCount || 0 }}</div>
          </div>
        </div>
        <el-divider />
        <div class="card-title" style="margin-bottom: 10px">最近开通</div>
        <div class="recent-list">
          <div v-for="item in stats.recentTenants || []" :key="item.id" class="recent-item">
            <div>
              <div class="recent-name">{{ item.name }}</div>
              <div class="tiny muted">{{ item.code }}</div>
            </div>
            <StatusTag type="tenant" :status="item.status" />
          </div>
          <el-empty v-if="!stats.recentTenants?.length" description="暂无租户" :image-size="60" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { platformApi } from '@/api'
import StatCard from '@/components/StatCard.vue'
import EChart from '@/components/EChart.vue'
import StatusTag from '@/components/StatusTag.vue'

const stats = ref<any>({})
const loading = ref(false)

const pieOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0, icon: 'circle' },
  series: [
    {
      type: 'pie',
      radius: ['45%', '70%'],
      center: ['50%', '44%'],
      itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      data: (stats.value.packageDistribution || []).map((item: any) => ({
        name: item.packageName,
        value: Number(item.count)
      }))
    }
  ]
}))

const load = async () => {
  loading.value = true
  try {
    stats.value = await platformApi.stats()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.revenue {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 12px 0 0;
}
.revenue-value {
  font-size: 34px;
  font-weight: 800;
  letter-spacing: -0.04em;
  margin-top: 4px;
}
.revenue-sub {
  font-size: 24px;
  font-weight: 700;
  margin-top: 4px;
}
.recent-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.recent-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f8fafc;
}
.recent-name {
  font-size: 13px;
  font-weight: 600;
}
</style>
