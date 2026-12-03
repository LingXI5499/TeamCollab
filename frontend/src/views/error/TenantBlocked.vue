<template>
  <div class="blocked-page">
    <el-result icon="warning" title="团队当前不可用" :sub-title="message">
      <template #extra>
        <p class="hint">套餐开通、续费与团队停用由团队 BOSS 处理；如需恢复使用，请联系团队 BOSS。</p>
        <el-button type="primary" @click="logout">退出登录</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

// 成员在团队未开通/过期/停用时看到的提示页，不暴露订单操作
const router = useRouter()
const userStore = useUserStore()
const perm = usePermissionStore()
const message = computed(() => userStore.user?.tenantAccess?.message || '团队套餐未开通或已过期')

async function logout() {
  await userStore.logout().catch(() => undefined)
  perm.reset()
  router.replace('/login')
}
</script>

<style scoped>
.blocked-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: var(--tc-bg);
}

.hint {
  max-width: 420px;
  margin: 0 auto 16px;
  color: var(--tc-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}
</style>
