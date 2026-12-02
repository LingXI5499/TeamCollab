<template>
  <div class="platform-dashboard">
    <div class="page-head">
      <div>
        <p class="eyebrow">PLATFORM OVERVIEW</p>
        <h1>平台看板</h1>
        <p>租户规模、收入指标、初始化漏斗与订单健康度。金额按人民币计，收入指标不等于利润。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="exportSnapshot">导出快照</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">开通租户</el-button>
      </div>
    </div>

    <div v-if="loading && !data" class="skeleton-grid">
      <div v-for="i in 4" :key="i" class="skeleton"></div>
    </div>

    <template v-else-if="data">
      <div class="kpis">
        <div class="kpi">
          <div class="kpi-top"><span>租户总数</span><span class="trend">{{ data.activeTenants }} 个正常</span></div>
          <b class="fig">{{ data.tenantTotal }}</b>
          <small>{{ data.paidTenants }} 个付费 · {{ data.trialTenants }} 个试用</small>
        </div>
        <div class="kpi">
          <div class="kpi-top"><span>MRR · 月度收入</span><span class="trend">当前生效租户</span></div>
          <b class="fig">¥{{ money(data.mrr) }}</b>
          <small>按套餐月价汇总，不含一次性合同</small>
        </div>
        <div class="kpi warn">
          <div class="kpi-top"><span>待处理订单</span><span class="trend">需跟进</span></div>
          <b class="fig">{{ data.pendingOrders + data.pendingRefunds }}</b>
          <small>待支付 {{ data.pendingOrders }} · 待退款 {{ data.pendingRefunds }}</small>
        </div>
        <div class="kpi">
          <div class="kpi-top"><span>席位使用</span><span class="trend">{{ seatRate }}%</span></div>
          <b class="fig">{{ data.seatUsed }}<em>/ {{ data.seatLimit }}</em></b>
          <small>已用 / 总席位</small>
        </div>
        <div class="kpi">
          <div class="kpi-top"><span>初始化待办</span><span class="trend">{{ data.pendingTenants }} 待激活</span></div>
          <b class="fig">{{ initializedCount }}<em>/ {{ data.tenantTotal }}</em></b>
          <small>已进入 ACTIVE 生命周期的租户</small>
        </div>
      </div>

      <div class="chart-grid">
        <section class="panel chart-main">
          <div class="panel-head">
            <div><h2>套餐分布</h2><p>按租户数 · 只统计未注销租户</p></div>
            <span class="badge">共 {{ data.tenantTotal }} 个租户</span>
          </div>
          <div ref="planChartEl" class="chart-box"></div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <div><h2>初始化漏斗</h2><p>开通 → 激活 → 初始化 → 首项目</p></div>
            <span class="badge amber">待优化</span>
          </div>
          <div class="funnel">
            <div v-for="step in funnel" :key="step.label" class="funnel-row">
              <span>{{ step.label }}</span>
              <div class="funnel-track"><i :style="{ width: step.percent + '%' }"></i></div>
              <b class="fig">{{ step.value }}</b>
            </div>
          </div>
          <p class="panel-note">生命周期来自 tenant.lifecycle_stage，激活与初始化由团队自己完成。</p>
        </section>

        <section class="panel">
          <div class="panel-head">
            <div><h2>订单状态</h2><p>当前平台订单快照</p></div>
            <span class="badge green">已支付 {{ data.paidOrders }}</span>
          </div>
          <div class="order-bar">
            <i class="paid" :style="{ flex: Math.max(data.paidOrders, 0.01) }"></i>
            <i class="pending" :style="{ flex: Math.max(data.pendingOrders, 0.01) }"></i>
            <i class="refund" :style="{ flex: Math.max(data.pendingRefunds, 0.01) }"></i>
          </div>
          <div class="order-legend">
            <span><i class="dot paid"></i>已支付 {{ data.paidOrders }}</span>
            <span><i class="dot pending"></i>待支付 {{ data.pendingOrders }}</span>
            <span><i class="dot refund"></i>退款处理中 {{ data.pendingRefunds }}</span>
          </div>
          <p v-if="!data.pendingOrders && !data.pendingRefunds" class="panel-note">当前没有待处理订单，客服可按日巡检。</p>
        </section>
      </div>

      <div class="bottom-grid">
        <section class="panel">
          <div class="panel-head">
            <div><h2>待处理队列</h2><p>按优先级排序，客服每天过一遍</p></div>
          </div>
          <div class="todo-list">
            <div v-for="todo in todos" :key="todo.title" class="todo">
              <span class="todo-mark" :class="todo.tone"></span>
              <div class="todo-main"><b>{{ todo.title }}</b><small>{{ todo.desc }}</small></div>
              <el-button link type="primary" @click="router.push(todo.path)">{{ todo.action }}</el-button>
            </div>
            <div v-if="!todos.length" class="empty-line">没有待处理项，平台运行正常。</div>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <div><h2>最近开通</h2><p>最新租户与初始化进度</p></div>
            <el-button link type="primary" @click="router.push('/platform/tenants')">全部租户</el-button>
          </div>
          <div v-if="data.recentTenants.length" class="recent-list">
            <button
              v-for="tenant in data.recentTenants"
              :key="tenant.id"
              type="button"
              class="recent-row"
              @click="router.push('/platform/tenants')"
            >
              <span class="recent-avatar">{{ tenant.tenantName.slice(0, 1) }}</span>
              <span class="recent-main">
                <b>{{ tenant.tenantName }}</b>
                <small>{{ tenant.tenantCode }} · {{ tenant.planName }} · {{ tenant.seatUsed }}/{{ tenant.seatLimit }} 席</small>
              </span>
              <span class="recent-state">{{ statusLabel(tenant.status) }}</span>
            </button>
          </div>
          <div v-else class="empty-line">还没有租户，先开通第一个团队。</div>
        </section>
      </div>
    </template>

    <el-dialog v-model="createVisible" title="开通租户" width="520px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <el-form-item label="团队名称" prop="tenantName">
          <el-input v-model="form.tenantName" placeholder="例如：星舟科技" />
        </el-form-item>
        <el-form-item label="行业">
          <el-input v-model="form.industry" placeholder="例如：软件 / 工程 / 法务" />
        </el-form-item>
        <el-form-item label="套餐" prop="planCode">
          <el-select v-model="form.planCode" style="width: 100%">
            <el-option label="Starter · 3 席" value="STARTER" />
            <el-option label="Team · 10 席" value="TEAM" />
            <el-option label="Business · 20 席" value="BUSINESS" />
            <el-option label="Enterprise · 50 席" value="ENTERPRISE" />
          </el-select>
        </el-form-item>
        <el-form-item label="席位" prop="seatLimit">
          <el-input-number v-model="form.seatLimit" :min="1" :max="500" />
        </el-form-item>
        <el-form-item label="所有者" prop="ownerName">
          <el-input v-model="form.ownerName" placeholder="所有者姓名" />
        </el-form-item>
        <el-form-item label="所有者邮箱" prop="ownerEmail">
          <el-input v-model="form.ownerEmail" placeholder="用于发送激活邀请" />
        </el-form-item>
      </el-form>
      <p class="dialog-note">客服代建只创建租户壳并发激活邀请；角色、成员、首个项目由团队所有者激活后自行初始化。</p>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建并发送邀请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { platformOpsApi, type PlatformDashboardVO } from '@/api/platform'
import { HttpError } from '@/api/http'
import { chartColor, useChart } from '@/components/charts/useChart'
import { money } from '@/utils/billingDict'

/**
 * 平台看板：所有数字来自 /api/platform/dashboard，不写死演示值。
 * 只展示运营元数据，不读团队任务、文档等业务正文。
 */
const router = useRouter()
const data = ref<PlatformDashboardVO | null>(null)
const loading = ref(false)

const { el: planChartEl, setOption, setEmpty } = useChart()

const seatRate = computed(() => {
  if (!data.value || !data.value.seatLimit) return 0
  return Math.round((data.value.seatUsed / data.value.seatLimit) * 100)
})

const initializedCount = computed(() => data.value?.lifecycle.find((x) => x.stage === 'ACTIVE')?.tenantCount ?? 0)

const funnel = computed(() => {
  const total = data.value?.tenantTotal || 0
  const active = data.value?.activeTenants || 0
  const initialized = initializedCount.value
  // 首项目阶段没有独立字段，用生命周期 ACTIVE 作为“已初始化”的保守口径
  return [
    { label: '已开通', value: total, percent: total ? 100 : 0 },
    { label: '所有者激活', value: active, percent: total ? Math.round((active / total) * 100) : 0 },
    { label: '团队初始化', value: initialized, percent: total ? Math.round((initialized / total) * 100) : 0 },
    { label: '首个项目', value: data.value?.recentTenants.filter((t) => t.firstProjectAt).length || 0, percent: 0 }
  ].map((item) => ({ ...item, percent: item.percent || (item.value > 0 ? 12 : 0) }))
})

const todos = computed(() => {
  if (!data.value) return []
  const list: Array<{ title: string; desc: string; action: string; path: string; tone: string }> = []
  if (data.value.pendingOrders) {
    list.push({
      title: `${data.value.pendingOrders} 笔订单待支付`,
      desc: '超过 2 小时未支付建议客服跟进，避免占住席位与优惠券。',
      action: '处理',
      path: '/platform/orders',
      tone: 'warn'
    })
  }
  if (data.value.pendingRefunds) {
    list.push({
      title: `${data.value.pendingRefunds} 笔退款待处理`,
      desc: '客服初审后由超管终审，金额与凭证需二次核对。',
      action: '去退款台',
      path: '/platform/refunds',
      tone: 'danger'
    })
  }
  if (data.value.pendingTenants) {
    list.push({
      title: `${data.value.pendingTenants} 个租户待激活`,
      desc: '所有者尚未完成激活，客服可发送提醒或协助代初始化。',
      action: '去初始化',
      path: '/platform/onboarding',
      tone: 'info'
    })
  }
  return list
})

function statusLabel(status: string) {
  return ({ ACTIVE: '正常', PENDING: '待激活', SUSPENDED: '已停用', CLOSED: '已注销' } as Record<string, string>)[status] || status
}

async function load() {
  loading.value = true
  try {
    data.value = await platformOpsApi.dashboard()
    await nextTick()
    renderChart()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function renderChart() {
  const slices = data.value?.planDistribution || []
  if (!slices.length) {
    setEmpty('暂无套餐分布')
    return
  }
  setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} 个租户（{d}%）' },
    legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, textStyle: { color: chartColor('--tc-text-secondary', '#5b5f66') } },
    color: [
      chartColor('--tc-primary', '#a8442a'),
      chartColor('--tc-chart-3', '#b07a35'),
      chartColor('--tc-chart-4', '#4f7d62'),
      chartColor('--tc-chart-5', '#7a7f87')
    ],
    series: [
      {
        type: 'pie',
        radius: ['52%', '72%'],
        center: ['50%', '44%'],
        avoidLabelOverlap: true,
        label: { show: false },
        data: slices.map((s) => ({ name: s.planName, value: s.tenantCount }))
      }
    ]
  })
}

function exportSnapshot() {
  if (!data.value) return
  const rows = [
    ['指标', '数值'],
    ['租户总数', data.value.tenantTotal],
    ['正常租户', data.value.activeTenants],
    ['试用租户', data.value.trialTenants],
    ['待激活租户', data.value.pendingTenants],
    ['付费租户', data.value.paidTenants],
    ['MRR', data.value.mrr],
    ['已用席位', data.value.seatUsed],
    ['总席位', data.value.seatLimit],
    ['待支付订单', data.value.pendingOrders],
    ['待退款', data.value.pendingRefunds]
  ]
  const csv = rows.map((row) => row.join(',')).join('\n')
  const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `platform-dashboard-${new Date().toISOString().slice(0, 10)}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

// ===== 开通租户 =====
const createVisible = ref(false)
const creating = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  tenantName: '',
  industry: '',
  planCode: 'TEAM',
  seatLimit: 10,
  ownerName: '',
  ownerEmail: ''
})
const rules: FormRules = {
  tenantName: [{ required: true, message: '请输入团队名称', trigger: 'blur' }],
  planCode: [{ required: true, message: '请选择套餐', trigger: 'change' }],
  seatLimit: [{ required: true, message: '请输入席位数', trigger: 'change' }],
  ownerName: [{ required: true, message: '请输入所有者姓名', trigger: 'blur' }],
  ownerEmail: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function openCreate() {
  createVisible.value = true
}

function resetForm() {
  formRef.value?.resetFields()
}

async function submitCreate() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await platformOpsApi.createTenant({ ...form })
    ElMessage.success('租户已创建，激活邀请已记录')
    createVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    creating.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.platform-dashboard {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  margin: 0;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.page-head h1 {
  margin: 4px 0 6px;
  color: var(--tc-text);
  font-size: 22px;
}
.page-head p:not(.eyebrow) {
  margin: 0;
  color: var(--tc-text-secondary);
  font-size: 12.5px;
  max-width: 680px;
}
.head-actions {
  display: flex;
  gap: 8px;
  flex: none;
}
.kpis {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
}
.kpi,
.panel {
  background: var(--tc-surface);
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  box-shadow: var(--tc-shadow);
}
.kpi {
  padding: 13px 14px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.kpi.warn {
  border-color: color-mix(in oklab, var(--tc-warning) 38%, var(--tc-border));
}
.kpi-top {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.trend {
  color: var(--tc-primary);
}
.kpi b {
  font-size: 25px;
  font-weight: 600;
  color: var(--tc-text);
  line-height: 1.1;
}
.kpi b em {
  font-size: 12px;
  color: var(--tc-text-muted);
  font-style: normal;
  margin-left: 3px;
}
.kpi small {
  color: var(--tc-text-muted);
  font-size: 10px;
}
.chart-grid {
  display: grid;
  grid-template-columns: 1.35fr 1fr 1fr;
  gap: 10px;
}
.bottom-grid {
  display: grid;
  grid-template-columns: 1.1fr 0.9fr;
  gap: 10px;
}
.panel {
  padding: 14px 15px;
}
.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}
.panel-head h2 {
  margin: 0 0 3px;
  color: var(--tc-text);
  font-size: 13px;
}
.panel-head p {
  margin: 0;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.badge {
  flex: none;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--tc-surface-2);
  color: var(--tc-text-secondary);
  font-size: 9.5px;
}
.badge.amber {
  color: var(--tc-warning);
  background: color-mix(in oklab, var(--tc-warning) 12%, transparent);
}
.badge.green {
  color: var(--tc-success);
  background: color-mix(in oklab, var(--tc-success) 12%, transparent);
}
.chart-box {
  height: 220px;
  margin-top: 4px;
}
.funnel {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 18px;
}
.funnel-row {
  display: grid;
  grid-template-columns: 84px 1fr 28px;
  align-items: center;
  gap: 8px;
  font-size: 10.5px;
  color: var(--tc-text-secondary);
}
.funnel-track {
  height: 8px;
  border-radius: 999px;
  background: var(--tc-surface-2);
  overflow: hidden;
}
.funnel-track i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--tc-primary);
  opacity: 0.72;
}
.funnel-row b {
  text-align: right;
  color: var(--tc-text);
  font-size: 11px;
}
.panel-note {
  margin: 14px 0 0;
  color: var(--tc-text-muted);
  font-size: 9.5px;
  line-height: 1.6;
}
.order-bar {
  display: flex;
  height: 10px;
  gap: 2px;
  margin-top: 22px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--tc-surface-2);
}
.order-bar i.paid { background: var(--tc-success); }
.order-bar i.pending { background: var(--tc-warning); }
.order-bar i.refund { background: var(--tc-primary); }
.order-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 12px;
  color: var(--tc-text-secondary);
  font-size: 9.5px;
}
.dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  margin-right: 4px;
  border-radius: 50%;
}
.dot.paid { background: var(--tc-success); }
.dot.pending { background: var(--tc-warning); }
.dot.refund { background: var(--tc-primary); }
.todo-list,
.recent-list {
  display: flex;
  flex-direction: column;
  margin-top: 10px;
}
.todo,
.recent-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px solid var(--tc-border);
}
.todo:last-child,
.recent-row:last-child {
  border-bottom: 0;
}
.todo-mark {
  width: 7px;
  height: 7px;
  flex: none;
  border-radius: 50%;
  background: var(--tc-info);
}
.todo-mark.warn { background: var(--tc-warning); }
.todo-mark.danger { background: var(--tc-danger); }
.todo-main {
  flex: 1;
  min-width: 0;
}
.todo-main b,
.recent-main b {
  display: block;
  color: var(--tc-text);
  font-size: 11.5px;
  font-weight: 500;
}
.todo-main small,
.recent-main small {
  display: block;
  margin-top: 2px;
  color: var(--tc-text-muted);
  font-size: 9.5px;
  line-height: 1.5;
}
.recent-row {
  width: 100%;
  border: 0;
  border-bottom: 1px solid var(--tc-border);
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.recent-avatar {
  width: 26px;
  height: 26px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--tc-ink);
  color: var(--tc-ink-text);
  font-size: 11px;
}
.recent-main {
  flex: 1;
  min-width: 0;
}
.recent-state {
  flex: none;
  color: var(--tc-text-muted);
  font-size: 9.5px;
}
.empty-line {
  padding: 22px 0;
  color: var(--tc-text-muted);
  font-size: 11px;
  text-align: center;
}
.skeleton-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
}
.skeleton {
  height: 94px;
  border-radius: var(--tc-radius);
  background: linear-gradient(90deg, var(--tc-surface-2), var(--tc-surface-3), var(--tc-surface-2));
  background-size: 200% 100%;
  animation: shimmer 1.2s infinite;
}
@keyframes shimmer {
  to { background-position: -200% 0; }
}
.dialog-note {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 10.5px;
  line-height: 1.6;
}
@media (max-width: 1180px) {
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .chart-grid,
  .bottom-grid { grid-template-columns: 1fr; }
}
</style>
