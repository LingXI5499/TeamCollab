<template>
  <div v-loading="loading" class="plan-section">
    <el-empty v-if="!loading && plans.length === 0" description="暂无可售套餐，请联系客服" />

    <div class="cards">
      <el-card v-for="plan in plans" :key="plan.id" shadow="hover" class="plan-card">
        <div class="head">
          <span class="name">{{ plan.planName }}</span>
          <el-tag size="small" type="info">v{{ plan.planVersion }}</el-tag>
        </div>

        <div class="price">
          <span class="symbol">¥</span>
          <span class="amount">{{ money(plan.monthlyPrice) }}</span>
          <span class="unit">/ 月</span>
        </div>
        <div class="discount">
          年付 {{ (plan.yearDiscount * 10).toFixed(1) }} 折 · 超席 ¥{{ money(plan.seatPrice) }}/席/月
        </div>

        <el-divider />

        <ul class="features">
          <li>席位 {{ plan.seatLimit }} 个</li>
          <li>项目 {{ plan.projectLimit }} 个</li>
          <li>存储 {{ plan.storageGb }} GB</li>
          <li>审计留存 {{ plan.auditDays }} 天</li>
          <li>自定义角色 {{ plan.customRoleLimit }} 个</li>
        </ul>

        <el-button type="primary" class="buy" @click="open(plan)">
          {{ plan.monthlyPrice === 0 ? '免费开通' : '购买 / 续费' }}
        </el-button>
      </el-card>
    </div>

    <OrderCreateDialog v-model="dialogVisible" :plan="selected" @created="onCreated" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { billingApi } from '@/api/billing'
import { HttpError } from '@/api/http'
import type { PlanVO } from '@/types/billing'
import { money } from '@/utils/billingDict'
import OrderCreateDialog from './OrderCreateDialog.vue'

/**
 * 套餐与价格：卡片式价目表 + 下单弹窗。
 * 价格只是"展示价"，最终应付以服务端重算为准（弹窗里也标了这一点）。
 */
const emit = defineEmits<{ (e: 'ordered'): void }>()

const loading = ref(false)
const plans = ref<PlanVO[]>([])
const dialogVisible = ref(false)
const selected = ref<PlanVO | null>(null)

async function load() {
  loading.value = true
  try {
    plans.value = await billingApi.plans()
  } catch (e) {
    ElMessage.error((e as HttpError).message)
  } finally {
    loading.value = false
  }
}

function open(plan: PlanVO) {
  selected.value = plan
  dialogVisible.value = true
}

function onCreated() {
  dialogVisible.value = false
  emit('ordered')
}

onMounted(load)
</script>

<style scoped>
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
}
.plan-card {
  display: flex;
  flex-direction: column;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.name {
  font-size: 16px;
  font-weight: 600;
  color: var(--tc-text);
}
.price {
  margin-top: 12px;
  color: var(--tc-primary);
}
.symbol {
  font-size: 16px;
}
.amount {
  font-size: 30px;
  font-weight: 700;
  margin: 0 4px;
}
.unit {
  font-size: 13px;
  color: var(--tc-text-secondary);
}
.discount {
  margin-top: 6px;
  font-size: 12px;
  color: var(--tc-text-muted);
}
.features {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  line-height: 1.9;
  color: var(--tc-text-secondary);
}
.buy {
  margin-top: 16px;
  width: 100%;
}
</style>
