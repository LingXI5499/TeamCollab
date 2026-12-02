<template>
  <div class="error-page">
    <h1>403</h1>
    <p>你没有访问该页面的权限</p>
    <el-button type="primary" @click="$router.replace('/workbench')">回到工作台</el-button>
  </div>
</template>

<script setup lang="ts">
// 无权限页：路由守卫在 meta.perm 校验失败时跳这里
</script>

<style scoped>
.error-page {
  min-height: 100vh;
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 12px;
  background: var(--tc-bg);
}
h1 {
  margin: 0;
  font-size: 56px;
  color: var(--tc-border-strong);
}
p {
  margin: 0;
  color: var(--tc-text-secondary);
}
</style>
