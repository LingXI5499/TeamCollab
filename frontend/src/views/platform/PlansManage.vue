<template>
  <div class="plans-page">
    <div class="page-head">
      <div>
        <div class="eyebrow">PLAN MANAGEMENT</div>
        <h1>套餐与价格</h1>
        <p>改价会生成新版本并下架旧版本；历史订单按各自版本履约，不会被新价影响。</p>
      </div>
      <el-button type="primary" @click="openCreate">新建套餐</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="plans" border stripe size="default">
        <el-table-column prop="planCode" label="编码" width="120" />
        <el-table-column prop="planName" label="名称" width="130" />
        <el-table-column label="版本" width="80">
          <template #default="{ row }">v{{ row.planVersion }}</template>
        </el-table-column>
        <el-table-column label="月价" width="110" align="right">
          <template #default="{ row }">¥{{ money(row.monthlyPrice) }}</template>
        </el-table-column>
        <el-table-column label="年付折扣" width="100" align="right">
          <template #default="{ row }">{{ (row.yearDiscount * 10).toFixed(1) }} 折</template>
        </el-table-column>
        <el-table-column label="含席位" width="90" align="right">
          <template #default="{ row }">{{ row.seatLimit }}</template>
        </el-table-column>
        <el-table-column label="超席单价" width="110" align="right">
          <template #default="{ row }">¥{{ money(row.seatPrice) }}</template>
        </el-table-column>
        <el-table-column label="项目/存储" width="120">
          <template #default="{ row }">{{ row.projectLimit }} / {{ row.storageGb }}G</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? '在售' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">改权益</el-button>
            <el-button link type="warning" @click="openPrice(row)">改价</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新建 -->
    <el-dialog v-model="createVisible" title="新建套餐" width="560px">
      <el-form :model="createForm" label-width="100px">
        <el-form-item label="编码" required>
          <el-input v-model="createForm.planCode" placeholder="大写字母，如 TEAM" />
        </el-form-item>
        <el-form-item label="名称" required><el-input v-model="createForm.planName" /></el-form-item>
        <el-form-item label="月价" required>
          <el-input-number v-model="createForm.monthlyPrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="含席位" required>
          <el-input-number v-model="createForm.seatLimit" :min="1" />
        </el-form-item>
        <el-form-item label="超席单价">
          <el-input-number v-model="createForm.seatPrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="项目上限">
          <el-input-number v-model="createForm.projectLimit" :min="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="create">创建</el-button>
      </template>
    </el-dialog>

    <!-- 改权益 -->
    <el-dialog v-model="editVisible" title="修改权益（不影响价格）" width="560px">
      <el-form :model="editForm" label-width="100px">
        <el-form-item label="名称"><el-input v-model="editForm.planName" /></el-form-item>
        <el-form-item label="含席位"><el-input-number v-model="editForm.seatLimit" :min="1" /></el-form-item>
        <el-form-item label="超席单价">
          <el-input-number v-model="editForm.seatPrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="项目上限"><el-input-number v-model="editForm.projectLimit" :min="1" /></el-form-item>
        <el-form-item label="存储 GB"><el-input-number v-model="editForm.storageGb" :min="0" /></el-form-item>
        <el-form-item label="审计天数"><el-input-number v-model="editForm.auditDays" :min="1" /></el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="editForm.status">
            <el-radio :value="1">在售</el-radio>
            <el-radio :value="0">下架</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 改价 -->
    <el-dialog v-model="priceVisible" title="调整价格（生成新版本）" width="520px">
      <el-alert
        type="warning"
        :closable="false"
        class="tip"
        title="改价的影响范围"
        description="新价格只对之后创建的订单生效；已成交订单按原版本履约，续费时按最新版本计算。"
      />
      <el-form :model="priceForm" label-width="110px">
        <el-form-item label="月价" required>
          <el-input-number v-model="priceForm.monthlyPrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="年付折扣" required>
          <el-input-number v-model="priceForm.yearDiscount" :min="0.1" :max="1" :step="0.05" :precision="2" />
          <span class="hint">0.8 表示八折</span>
        </el-form-item>
        <el-form-item label="超席单价" required>
          <el-input-number v-model="priceForm.seatPrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="生效日期">
          <el-date-picker v-model="priceForm.effectiveFrom" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="priceVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="savePrice">确认改价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { platformApi } from '@/api/platform'
import { HttpError } from '@/api/http'
import type { PlanVO } from '@/types/billing'
import { money } from '@/utils/billingDict'

/**
 * 套餐维护（平台超管）。
 *
 * 页面刻意把"改权益"和"改价"分成两个入口：
 *   改权益 → 直接更新当前版本，不影响任何历史订单
 *   改价   → 生成新版本 + 下架旧版本，历史订单按自己下单时的版本履约
 * 合成一个表单最容易出现"改个席位顺手把价格也改了"的事故。
 */
const loading = ref(false)
const submitting = ref(false)
const plans = ref<PlanVO[]>([])

const createVisible = ref(false)
const editVisible = ref(false)
const priceVisible = ref(false)
const current = ref<PlanVO | null>(null)

const createForm = reactive({
  planCode: '',
  planName: '',
  monthlyPrice: 0,
  seatLimit: 5,
  seatPrice: 0,
  projectLimit: 5
})

const editForm = reactive({
  planName: '',
  seatLimit: 1,
  seatPrice: 0,
  projectLimit: 1,
  storageGb: 0,
  auditDays: 30,
  status: 1
})

const priceForm = reactive({
  monthlyPrice: 0,
  yearDiscount: 0.8,
  seatPrice: 0,
  effectiveFrom: ''
})

async function load() {
  loading.value = true
  try {
    plans.value = await platformApi.plans()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  createForm.planCode = ''
  createForm.planName = ''
  createForm.monthlyPrice = 0
  createForm.seatLimit = 5
  createForm.seatPrice = 0
  createForm.projectLimit = 5
  createVisible.value = true
}

async function create() {
  if (!createForm.planCode.trim() || !createForm.planName.trim()) {
    ElMessage.warning('编码与名称不能为空')
    return
  }
  submitting.value = true
  try {
    await platformApi.createPlan({ ...createForm })
    ElMessage.success('套餐已创建')
    createVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

function openEdit(row: PlanVO) {
  current.value = row
  editForm.planName = row.planName
  editForm.seatLimit = row.seatLimit
  editForm.seatPrice = Number(row.seatPrice)
  editForm.projectLimit = row.projectLimit
  editForm.storageGb = row.storageGb
  editForm.auditDays = row.auditDays
  editForm.status = row.status
  editVisible.value = true
}

async function saveEdit() {
  if (!current.value) return
  submitting.value = true
  try {
    await platformApi.updatePlan(current.value.id, { ...editForm })
    ElMessage.success('权益已更新')
    editVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

function openPrice(row: PlanVO) {
  current.value = row
  priceForm.monthlyPrice = Number(row.monthlyPrice)
  priceForm.yearDiscount = Number(row.yearDiscount)
  priceForm.seatPrice = Number(row.seatPrice)
  priceForm.effectiveFrom = ''
  priceVisible.value = true
}

async function savePrice() {
  if (!current.value) return
  try {
    await ElMessageBox.confirm(
      '改价会生成新版本并下架当前版本，新订单按新价格计算。确认继续？',
      '确认改价',
      { type: 'warning' }
    )
  } catch {
    return
  }
  submitting.value = true
  try {
    await platformApi.changePlanPrice(current.value.id, {
      monthlyPrice: priceForm.monthlyPrice,
      yearDiscount: priceForm.yearDiscount,
      seatPrice: priceForm.seatPrice,
      effectiveFrom: priceForm.effectiveFrom || undefined
    })
    ElMessage.success('已生成新版本')
    priceVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.plans-page {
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
.tip {
  margin-bottom: 14px;
}
.hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--tc-text-muted);
}
</style>
