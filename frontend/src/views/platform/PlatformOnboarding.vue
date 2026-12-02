<template>
  <div class="onboarding-page">
    <div class="page-head">
      <div>
        <p class="eyebrow">PROVISIONING & ONBOARDING</p>
        <h1>开通与初始化</h1>
        <p>客服代建、自助申请、团队自初始化三条路都受套餐、席位与审批约束；平台不能代替团队建项目。</p>
      </div>
      <div class="head-actions">
        <el-button :icon="Promotion" @click="applyVisible = true">模拟自助申请</el-button>
        <el-button type="primary" :icon="Plus" @click="router.push('/platform/tenants')">客服代建租户</el-button>
      </div>
    </div>

    <div class="route-cards">
      <article class="route-card">
        <div class="route-top"><span class="route-kicker">推荐 · B2B</span><span class="badge">7 个待开通</span></div>
        <h2>客服代建</h2>
        <p>适合 10 席以上、对公合同、发票或私有化需求。客服在后台开通并发出所有者激活邀请。</p>
        <ul>
          <li>客服收集团队资料与合同</li>
          <li>平台创建租户 / 套餐 / 席位</li>
          <li>所有者激活后做团队初始化</li>
        </ul>
        <div class="route-foot"><span>3–5 个工作日</span><el-button link type="primary" @click="router.push('/platform/tenants')">开始代建</el-button></div>
      </article>

      <article class="route-card">
        <div class="route-top"><span class="route-kicker">1–2 天</span><span class="badge teal">{{ pendingApplies }} 个待审批</span></div>
        <h2>自助注册 + 申请</h2>
        <p>用户注册后提交团队名称、行业、套餐和席位；平台审核通过后自动开通，适合 Starter / Team 小团队。</p>
        <ul>
          <li>自助注册，不需要销售介入</li>
          <li>平台审核域名 / 席位 / 重复租户</li>
          <li>审核通过后发激活邀请</li>
        </ul>
        <div class="route-foot"><span>自助申请上限 10 席</span><el-button link type="primary" @click="applyVisible = true">模拟申请</el-button></div>
      </article>

      <article class="route-card">
        <div class="route-top"><span class="route-kicker">受限</span><span class="badge amber">{{ initializedCount }} / {{ tenantTotal }} 已初始化</span></div>
        <h2>团队自初始化</h2>
        <p>已开通租户的所有者 / 管理员在团队端完成团队资料、默认角色、成员邀请与项目模板。</p>
        <ul>
          <li>OWNER 可全量初始化</li>
          <li>ADMIN 需 owner 授权，不能改套餐</li>
          <li>MEMBER 只能申请加入或参与</li>
        </ul>
        <div class="route-foot"><span>平台不代替团队建项目</span><el-button link type="primary" @click="router.push('/platform/tenants')">查看租户</el-button></div>
      </article>
    </div>

    <div class="callout">
      <div><b>客服代初始化（需 owner 授权）：</b>团队把资料交给客服后，客服可代填团队资料、默认角色、邀请成员与项目模板；不能代替 owner 激活、创建首个项目或修改套餐。</div>
      <el-button @click="router.push('/platform/tenants')">代初始化入口</el-button>
    </div>

    <section class="flow">
      <div v-for="(step, index) in flow" :key="step.title" class="flow-step">
        <span class="flow-num">{{ index + 1 }}</span>
        <b>{{ step.title }}</b>
        <small>{{ step.desc }}</small>
      </div>
    </section>

    <div class="two-col">
      <section class="panel">
        <div class="panel-head"><div><h2>谁能参与初始化</h2><p>权限按角色收敛；平台客服不能代替团队建项目</p></div><span class="badge">RBAC</span></div>
        <el-table :data="matrix" size="small" border>
          <el-table-column prop="action" label="动作" min-width="150" />
          <el-table-column prop="support" label="平台客服" width="90" />
          <el-table-column prop="owner" label="团队所有者" width="96" />
          <el-table-column prop="admin" label="团队管理员" width="96" />
          <el-table-column prop="member" label="团队成员" width="96" />
        </el-table>
      </section>

      <section class="panel">
        <div class="panel-head"><div><h2>限制规则</h2><p>防止重复租户、越权初始化与无限试用</p></div><span class="badge amber">硬约束</span></div>
        <div class="rules">
          <div v-for="rule in rules" :key="rule.title" class="rule"><b>{{ rule.title }}</b><span>{{ rule.desc }}</span></div>
        </div>
      </section>
    </div>

    <section class="table-card">
      <div class="panel-head">
        <div><h2>团队申请与审批</h2><p>自助注册或客服代录的申请；可审批、拒绝或转人工</p></div>
        <div class="table-actions">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="reload">
            <el-option label="待审批" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已拒绝" value="REJECTED" />
          </el-select>
          <el-button :icon="Plus" size="small" @click="applyVisible = true">新建申请</el-button>
        </div>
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
        <el-table-column label="申请号" width="150">
          <template #default="{ row }"><span class="mono">{{ row.applyNo }}</span></template>
        </el-table-column>
        <el-table-column label="团队 / 申请人" min-width="220">
          <template #default="{ row }">
            <div class="name-cell">
              <span class="avatar">{{ row.teamName.slice(0, 1) }}</span>
              <div><b>{{ row.teamName }}</b><small>{{ row.ownerName }} · {{ row.ownerEmail }}</small></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="套餐" width="100">
          <template #default="{ row }"><el-tag size="small" effect="plain">{{ planName(row.planCode) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="seatCount" label="席位" width="70" />
        <el-table-column label="来源" width="90">
          <template #default="{ row }">{{ row.source === 'SELF' ? '自助' : '客服' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ timeText(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="92">
          <template #default="{ row }"><el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <el-button link type="primary" :loading="actingId === row.id" @click="approve(row)">通过</el-button>
              <el-button link type="danger" @click="reject(row)">拒绝</el-button>
            </template>
            <span v-else class="muted">{{ row.rejectReason || '已处理' }}</span>
          </template>
        </el-table-column>
      </AppTable>
    </section>

    <el-dialog v-model="applyVisible" title="模拟自助申请" width="500px" @closed="resetApply">
      <el-form ref="applyFormRef" :model="applyForm" :rules="applyRules" label-width="86px">
        <el-form-item label="团队名称" prop="teamName"><el-input v-model="applyForm.teamName" /></el-form-item>
        <el-form-item label="行业"><el-input v-model="applyForm.industry" /></el-form-item>
        <el-form-item label="申请人" prop="ownerName"><el-input v-model="applyForm.ownerName" /></el-form-item>
        <el-form-item label="邮箱" prop="ownerEmail"><el-input v-model="applyForm.ownerEmail" /></el-form-item>
        <el-form-item label="套餐" prop="planCode">
          <el-select v-model="applyForm.planCode" style="width: 100%">
            <el-option label="Starter · 3 席" value="STARTER" />
            <el-option label="Team · 10 席" value="TEAM" />
          </el-select>
        </el-form-item>
        <el-form-item label="席位" prop="seatCount"><el-input-number v-model="applyForm.seatCount" :min="1" :max="10" /></el-form-item>
      </el-form>
      <p class="dialog-note">自助申请最多 10 席；超过 10 席请走客服代建。提交后进入待审批队列，审批通过才创建租户。</p>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Promotion } from '@element-plus/icons-vue'
import AppTable from '@/components/AppTable.vue'
import { platformOpsApi, type PlatformTenantApplyVO } from '@/api/platform'
import { HttpError } from '@/api/http'

/**
 * 开通与初始化：原型里的三条路径、权限矩阵、限制规则与申请审批都在这里。
 * 申请单可真实创建与审批，审批通过会生成待激活租户。
 */
const router = useRouter()
const loading = ref(false)
const rows = ref<PlatformTenantApplyVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive<{ status?: string }>({})

const pendingApplies = ref(0)
const tenantTotal = ref(0)
const initializedCount = ref(0)

const flow = [
  { title: '团队提供信息', desc: '名称、行业、域名、席位、发票' },
  { title: '平台审核 / 开通', desc: '套餐、优惠券、席位与数据区域' },
  { title: '所有者激活', desc: '设置密码、2FA、接受邀请' },
  { title: '团队初始化', desc: '资料、角色、成员、模板、首项目' }
]

const matrix = [
  { action: '代建 / 开通租户', support: '✓', owner: '申请', admin: '✕', member: '✕' },
  { action: '提交团队申请', support: '✓ 审核', owner: '✓', admin: '代提交', member: '需邀请' },
  { action: '激活所有者账号', support: '✕', owner: '✓ 本人', admin: '✕', member: '✕' },
  { action: '初始化团队资料', support: '授权后', owner: '✓', admin: '授权后', member: '申请' },
  { action: '邀请成员 / 分配角色', support: '✕', owner: '✓', admin: '✓ 席位内', member: '✕' },
  { action: '调整套餐 / 席位', support: '✓ 审批', owner: '申请变更', admin: '✕', member: '✕' },
  { action: '创建项目 / 任务', support: '✕', owner: '✓', admin: '✓', member: '被指派' }
]

const rules = [
  { title: '席位', desc: 'Starter 3 席、Team 10 席；自助申请不超过 10 席，超过走客服代建。' },
  { title: '试用', desc: 'Starter 7 天、Team 14 天；同一域名只能试用一次，到期转付费或冻结。' },
  { title: '重复', desc: '一个所有者最多持有 1 个活跃租户；重复团队名 / 域名进入人工审核。' },
  { title: '企业版', desc: 'Enterprise 必须客服 + 超管双审批，支持对公、合同、发票与 SLA。' },
  { title: '优惠', desc: '单笔订单最多 1 张优惠券；年付与优惠券可叠加，退款时按比例回收权益。' },
  { title: '越权', desc: '管理员初始化需 owner 授权；成员只能申请加入，不能改套餐、角色或审计策略。' }
]

function planName(code: string) {
  return ({ STARTER: 'Starter', TEAM: 'Team', BUSINESS: 'Business', ENTERPRISE: 'Enterprise' } as Record<string, string>)[code] || code
}

function statusLabel(status: string) {
  return ({ PENDING: '待审批', APPROVED: '已通过', REJECTED: '已拒绝' } as Record<string, string>)[status] || status
}

function statusType(status: string): 'warning' | 'success' | 'danger' | 'info' {
  if (status === 'PENDING') return 'warning'
  if (status === 'APPROVED') return 'success'
  if (status === 'REJECTED') return 'danger'
  return 'info'
}

function timeText(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

async function load() {
  loading.value = true
  try {
    const result = await platformOpsApi.applies({ status: query.status || undefined, page: page.value, size: size.value })
    rows.value = result.items
    total.value = result.total
    if (!query.status) pendingApplies.value = result.total
    if (query.status === 'PENDING') pendingApplies.value = result.total
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  try {
    const dashboard = await platformOpsApi.dashboard()
    tenantTotal.value = dashboard.tenantTotal
    initializedCount.value = dashboard.lifecycle.find((x) => x.stage === 'ACTIVE')?.tenantCount ?? 0
  } catch {
    // KPI 失败不阻塞列表
  }
}

function reload() {
  page.value = 1
  void load()
}

const actingId = ref('')
async function approve(row: PlatformTenantApplyVO) {
  try {
    await ElMessageBox.confirm(
      `通过 ${row.teamName} 的申请？将创建 ${row.seatCount} 席的 ${planName(row.planCode)} 租户，并等待所有者激活。`,
      '审批通过',
      { type: 'warning' }
    )
    actingId.value = row.id
    await platformOpsApi.approveApply(row.id)
    ElMessage.success('已通过，租户已创建')
    await Promise.all([load(), loadSummary()])
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error((e as HttpError).message)
  } finally {
    actingId.value = ''
  }
}

async function reject(row: PlatformTenantApplyVO) {
  try {
    const { value } = await ElMessageBox.prompt('填写拒绝原因，申请方会看到这句话。', '拒绝申请', {
      inputPlaceholder: '例如：域名与已有租户重复',
      inputValidator: (v) => (v && v.trim().length >= 2 ? true : '请填写至少 2 个字的原因')
    })
    await platformOpsApi.rejectApply(row.id, value.trim())
    ElMessage.success('已拒绝')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error((e as HttpError).message)
  }
}

// ===== 模拟自助申请 =====
const applyVisible = ref(false)
const applying = ref(false)
const applyFormRef = ref<FormInstance>()
const applyForm = reactive({
  teamName: '',
  industry: '',
  ownerName: '',
  ownerEmail: '',
  planCode: 'TEAM',
  seatCount: 10
})
const applyRules: FormRules = {
  teamName: [{ required: true, message: '请输入团队名称', trigger: 'blur' }],
  ownerName: [{ required: true, message: '请输入申请人', trigger: 'blur' }],
  ownerEmail: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
  ],
  planCode: [{ required: true, message: '请选择套餐', trigger: 'change' }],
  seatCount: [{ required: true, message: '请输入席位', trigger: 'change' }]
}

function resetApply() {
  applyFormRef.value?.resetFields()
}

async function submitApply() {
  if (!applyFormRef.value) return
  const valid = await applyFormRef.value.validate().catch(() => false)
  if (!valid) return
  applying.value = true
  try {
    await platformOpsApi.createApply({ ...applyForm })
    ElMessage.success('申请已提交，等待审批')
    applyVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    applying.value = false
  }
}

onMounted(() => {
  void load()
  void loadSummary()
})
</script>

<style scoped>
.onboarding-page {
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
  max-width: 740px;
}
.head-actions { display: flex; gap: 8px; flex: none; }
.route-cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.route-card,
.panel,
.table-card {
  padding: 15px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
  box-shadow: var(--tc-shadow);
}
.route-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.route-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.route-kicker {
  color: var(--tc-text-muted);
  font-size: 9.5px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.badge {
  flex: none;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--tc-surface-2);
  color: var(--tc-text-secondary);
  font-size: 9.5px;
}
.badge.teal { color: var(--tc-info); background: color-mix(in oklab, var(--tc-info) 12%, transparent); }
.badge.amber { color: var(--tc-warning); background: color-mix(in oklab, var(--tc-warning) 12%, transparent); }
.route-card h2 { margin: 2px 0 0; color: var(--tc-text); font-size: 15px; }
.route-card p { margin: 0; color: var(--tc-text-secondary); font-size: 11px; line-height: 1.65; }
.route-card ul { margin: 4px 0; padding-left: 16px; color: var(--tc-text-muted); font-size: 10.5px; line-height: 1.8; }
.route-foot {
  margin-top: auto;
  padding-top: 8px;
  border-top: 1px solid var(--tc-border);
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: var(--tc-text-muted);
  font-size: 9.5px;
}
.callout {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 15px;
  border: 1px solid color-mix(in oklab, var(--tc-info) 30%, var(--tc-border));
  border-radius: var(--tc-radius);
  background: color-mix(in oklab, var(--tc-info) 6%, var(--tc-surface));
  color: var(--tc-text-secondary);
  font-size: 11px;
  line-height: 1.65;
}
.callout b { color: var(--tc-text); }
.flow {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
}
.flow-step {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 11px 13px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius);
  background: var(--tc-surface);
}
.flow-num {
  width: 22px;
  height: 22px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--tc-ink);
  color: var(--tc-ink-text);
  font-family: var(--tc-font-figure);
  font-size: 10px;
}
.flow-step b { display: block; color: var(--tc-text); font-size: 11px; }
.flow-step small { display: block; color: var(--tc-text-muted); font-size: 9.5px; }
.two-col {
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
  gap: 10px;
}
.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 10px;
}
.panel-head h2 { margin: 0 0 3px; color: var(--tc-text); font-size: 13px; }
.panel-head p { margin: 0; color: var(--tc-text-muted); font-size: 10.5px; }
.rules { display: flex; flex-direction: column; gap: 9px; }
.rule { display: grid; grid-template-columns: 56px 1fr; gap: 8px; font-size: 10.5px; line-height: 1.6; }
.rule b { color: var(--tc-text); font-weight: 500; }
.rule span { color: var(--tc-text-secondary); }
.table-card { padding: 14px 15px; }
.table-actions { display: flex; gap: 8px; align-items: center; }
.name-cell { display: flex; align-items: center; gap: 8px; }
.avatar {
  width: 26px; height: 26px; flex: none; display: grid; place-items: center;
  border-radius: 50%; background: var(--tc-ink); color: var(--tc-ink-text); font-size: 10px;
}
.name-cell b { display: block; color: var(--tc-text); font-size: 11px; font-weight: 500; }
.name-cell small { display: block; color: var(--tc-text-muted); font-size: 9.5px; }
.mono { font-family: var(--tc-font-figure); font-size: 10.5px; }
.muted { color: var(--tc-text-muted); font-size: 9.5px; }
.dialog-note { margin: 4px 0 0; color: var(--tc-text-muted); font-size: 10.5px; line-height: 1.6; }
@media (max-width: 1180px) {
  .route-cards,
  .flow,
  .two-col { grid-template-columns: 1fr; }
}
</style>
