<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>统计</h2>
        <p>项目、任务与人员参与情况分析</p>
      </div>
      <el-button :loading="loading" @click="load">刷新数据</el-button>
    </div>

    <div class="grid-4">
      <StatCard label="团队成员" :value="overview.memberCount || 0" icon="UserFilled" color="#2563eb" />
      <StatCard label="项目数量" :value="overview.projectCount || 0" icon="Folder" color="#7c3aed" />
      <StatCard label="任务总数" :value="overview.taskCount || 0" icon="List" color="#0891b2" />
      <StatCard label="我的任务" :value="overview.myTaskCount || 0" icon="User" color="#d97706" />
    </div>

    <div class="grid-2">
      <div class="card card-pad">
        <div class="card-title">
          <span>项目任务分布</span>
          <span class="tiny muted">按状态统计</span>
        </div>
        <EChart :option="projectOption" height="320px" />
      </div>
      <div class="card card-pad">
        <div class="card-title">
          <span>人员任务分布</span>
          <span class="tiny muted">Top 10 成员</span>
        </div>
        <EChart :option="memberOption" height="320px" />
      </div>
    </div>

    <div class="card card-pad">
      <div class="card-title">项目统计</div>
      <el-table :data="overview.projects || []" style="width: 100%">
        <el-table-column prop="projectName" label="项目" min-width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag type="project" :status="row.status" /></template>
        </el-table-column>
        <el-table-column prop="total" label="任务数" width="90" />
        <el-table-column prop="notStarted" label="未开始" width="90" />
        <el-table-column prop="inProgress" label="进行中" width="90" />
        <el-table-column prop="done" label="已完成" width="90" />
        <el-table-column prop="overdue" label="逾期" width="90" />
        <el-table-column label="完成度" min-width="180">
          <template #default="{ row }">
            <el-progress :percentage="row.progress" :stroke-width="8" />
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card card-pad">
      <div class="card-title">人员任务统计</div>
      <el-table :data="overview.members || []" style="width: 100%">
        <el-table-column prop="userName" label="成员" width="130" />
        <el-table-column prop="departmentName" label="部门" width="130">
          <template #default="{ row }">{{ row.departmentName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="positionName" label="岗位" width="130">
          <template #default="{ row }">{{ row.positionName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="projectCount" label="参与项目" width="100" />
        <el-table-column prop="total" label="任务数" width="100" />
        <el-table-column prop="done" label="已完成" width="100" />
        <el-table-column prop="inProgress" label="进行中" width="100" />
        <el-table-column prop="overdue" label="逾期" width="100" />
        <el-table-column label="完成率" min-width="160">
          <template #default="{ row }">
            <el-progress :percentage="rate(row)" :stroke-width="8" />
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { tenantApi } from '@/api'
import StatCard from '@/components/StatCard.vue'
import EChart from '@/components/EChart.vue'
import StatusTag from '@/components/StatusTag.vue'

const overview = ref<any>({})
const loading = ref(false)

const rate = (row: any) => (row.total ? Math.round((row.done * 100) / row.total) : 0)

const projectOption = computed(() => {
  const projects = overview.value.projects || []
  return {
    tooltip: { trigger: 'axis' },
    legend: { bottom: 0, icon: 'circle' },
    grid: { left: 40, right: 20, top: 20, bottom: 60 },
    xAxis: {
      type: 'category',
      data: projects.map((p: any) => p.projectName),
      axisLabel: { interval: 0, rotate: projects.length > 4 ? 25 : 0, fontSize: 11 }
    },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '未开始', type: 'bar', stack: 'total', data: projects.map((p: any) => p.notStarted), itemStyle: { color: '#94a3b8' } },
      { name: '进行中', type: 'bar', stack: 'total', data: projects.map((p: any) => p.inProgress), itemStyle: { color: '#2563eb' } },
      { name: '已完成', type: 'bar', stack: 'total', data: projects.map((p: any) => p.done), itemStyle: { color: '#16a34a' } },
      { name: '逾期', type: 'bar', stack: 'total', data: projects.map((p: any) => p.overdue), itemStyle: { color: '#dc2626' } }
    ]
  }
})

const memberOption = computed(() => {
  const members = [...(overview.value.members || [])]
    .sort((a: any, b: any) => b.total - a.total)
    .slice(0, 10)
    .reverse()
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 80, right: 24, top: 20, bottom: 24 },
    xAxis: { type: 'value', minInterval: 1 },
    yAxis: { type: 'category', data: members.map((m: any) => m.userName), axisLabel: { fontSize: 11 } },
    series: [
      {
        type: 'bar',
        data: members.map((m: any) => m.total),
        barWidth: 14,
        itemStyle: { color: '#2563eb', borderRadius: [4, 4, 0, 0] }
      }
    ]
  }
})

const load = async () => {
  loading.value = true
  try {
    overview.value = await tenantApi.statsOverview()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>
