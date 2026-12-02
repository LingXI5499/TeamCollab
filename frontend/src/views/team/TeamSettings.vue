<template>
  <div class="settings-page">
    <header class="page-head">
      <div>
        <p class="eyebrow">TEAM / SETTINGS</p>
        <h1>团队设置</h1>
        <p class="sub">团队资料、席位与数据处置。当前版本的团队资料由平台开通时确定，团队侧只读展示。</p>
      </div>
      <el-button @click="load">刷新</el-button>
    </header>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <div class="settings-grid">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h2>团队资料</h2>
            <p>团队名称、编号与负责人由平台建档，修改需平台客服协助。</p>
          </div>
          <el-tag size="small" effect="plain">只读</el-tag>
        </div>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="团队名称">{{ team?.tenantName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="团队编号">{{ team?.tenantCode || '—' }}</el-descriptions-item>
          <el-descriptions-item label="所属套餐">{{ team?.planCode || '—' }}</el-descriptions-item>
          <el-descriptions-item label="团队负责人">{{ team?.ownerName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="团队状态">
            <el-tag size="small" :type="team?.status === 'ACTIVE' ? 'success' : 'info'" effect="plain">
              {{ team?.status === 'ACTIVE' ? '正常' : team?.status || '—' }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>
      </section>

      <section class="panel">
        <div class="panel-head">
          <div>
            <h2>席位与配额</h2>
            <p>席位按成员记录占用，待接受邀请也占名额；撤回邀请或移除成员会立即释放。</p>
          </div>
          <el-button link type="primary" @click="router.push('/billing')">套餐与账单</el-button>
        </div>
        <div class="seat-meter">
          <div class="seat-top">
            <b>{{ team?.seatUsed ?? 0 }}</b>
            <span>/ {{ team?.seatLimit ?? 0 }} 个席位</span>
          </div>
          <el-progress
            :percentage="seatPercent"
            :stroke-width="8"
            :show-text="false"
            :color="seatPercent >= 90 ? 'var(--tc-danger)' : 'var(--tc-accent)'"
          />
          <p class="seat-note">
            {{ seatPercent >= 90 ? '席位接近上限，邀请新成员前先扩容或移除成员。' : '席位充足，可以继续邀请成员。' }}
          </p>
        </div>
        <el-button class="panel-action" @click="router.push('/team/members')">管理成员与席位</el-button>
      </section>

      <section class="panel">
        <div class="panel-head">
          <div>
            <h2>协作与权限</h2>
            <p>团队角色、权限目录与侧栏菜单都在角色权限页统一维护。</p>
          </div>
        </div>
        <ul class="link-list">
          <li>
            <div><b>角色权限</b><span>组长、管理员、成员能做什么</span></div>
            <el-button link type="primary" @click="router.push('/settings/roles')">进入</el-button>
          </li>
          <li>
            <div><b>权限目录</b><span>团队域 27 项权限码与授予情况</span></div>
            <el-button link type="primary" @click="router.push('/settings/permissions')">查看</el-button>
          </li>
          <li>
            <div><b>菜单配置</b><span>不同身份登录时侧栏看到什么</span></div>
            <el-button link type="primary" @click="router.push('/settings/menus')">配置</el-button>
          </li>
        </ul>
      </section>

      <section class="panel danger-panel">
        <div class="panel-head">
          <div>
            <h2>数据与注销</h2>
            <p>注销会停止团队服务并进入数据打包流程；打包完成后按约定期限删除。</p>
          </div>
        </div>
        <div class="danger-row">
          <div>
            <b>申请注销团队</b>
            <p>仅组长可发起，需平台审批。演示环境不自动执行删除。</p>
          </div>
          <el-button disabled>联系平台客服</el-button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { teamApi } from '@/api'
import { HttpError } from '@/api/http'
import { useUserStore } from '@/stores/user'

// 团队设置：资料只读展示，席位与权限入口聚合；注销入口保留但不在演示环境直接执行
interface TeamDetail {
  tenantName?: string
  tenantCode?: string
  planCode?: string
  ownerName?: string
  status?: string
  seatLimit?: number
  seatUsed?: number
}

const router = useRouter()
const userStore = useUserStore()
const team = ref<TeamDetail | null>(null)
const error = ref('')

const seatPercent = computed(() => {
  const limit = team.value?.seatLimit || 0
  if (!limit) return 0
  return Math.min(100, Math.round(((team.value?.seatUsed || 0) / limit) * 100))
})

async function load() {
  error.value = ''
  try {
    if (!userStore.currentTenantId) return
    team.value = (await teamApi.detail(userStore.currentTenantId)) as TeamDetail
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '团队设置加载失败'
  }
}

onMounted(load)
</script>

<style scoped>
.settings-page {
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
.eyebrow {
  margin: 0 0 6px;
  color: var(--tc-text-muted);
  font-size: 10px;
  letter-spacing: 0.14em;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
}
.sub {
  max-width: 760px;
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 12px;
  line-height: 1.7;
}
.settings-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
.panel {
  padding: 16px;
  border: 1px solid var(--tc-border);
  border-radius: 8px;
  background: var(--tc-surface);
}
.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}
.panel-head h2 {
  margin: 0;
  font-size: 15px;
}
.panel-head p {
  margin: 4px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
  line-height: 1.6;
}
.seat-meter {
  padding: 4px 0 12px;
}
.seat-top {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-bottom: 8px;
}
.seat-top b {
  font-family: var(--tc-font-figure);
  font-size: 28px;
  font-weight: 500;
}
.seat-top span {
  color: var(--tc-text-muted);
  font-size: 12px;
}
.seat-note {
  margin: 8px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
}
.panel-action {
  width: 100%;
}
.link-list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.link-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-top: 1px solid var(--tc-border);
}
.link-list li:first-child {
  border-top: 0;
  padding-top: 0;
}
.link-list b {
  display: block;
  font-size: 12px;
}
.link-list span {
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
.danger-panel {
  border-color: color-mix(in oklab, var(--tc-danger) 32%, var(--tc-border));
}
.danger-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px;
  border: 1px solid var(--tc-border);
  border-radius: 6px;
  background: var(--tc-surface-2);
}
.danger-row b {
  font-size: 12px;
}
.danger-row p {
  margin: 3px 0 0;
  color: var(--tc-text-muted);
  font-size: 10.5px;
}
@media (max-width: 1000px) {
  .settings-grid {
    grid-template-columns: 1fr;
  }
}
</style>
