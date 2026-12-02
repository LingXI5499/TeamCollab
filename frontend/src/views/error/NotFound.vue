<template>
  <div class="error-page">
    <h1>404</h1>
    <p>页面不存在或已被移除</p>
    <el-button type="primary" @click="$router.replace('/workbench')">回到工作台</el-button>
  </div>
</template>

<script setup lang="ts">
// 兜底路由：pathMatch 匹配不到任何路由时来这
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
