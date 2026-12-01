<template>
  <div class="placeholder">
    <div class="box">
      <h2>{{ title }}</h2>
      <p>{{ desc }}</p>
      <el-tag v-if="owner" type="info" size="small">归属：{{ owner }}</el-tag>
    </div>
  </div>
</template>

<script setup lang="ts">
/**
 * 业务页占位组件。
 *
 * 阶段 0 用它在路由表里占位，保证应用能跑、导航能点通。
 * 三条线开工后，各自把占位页替换成真实实现，**不要保留占位**。
 */
withDefaults(
  defineProps<{
    title: string
    desc?: string
    owner?: string
  }>(),
  {
    desc: '该页面尚未实现',
    owner: ''
  }
)
</script>

<style scoped>
.placeholder {
  height: 60vh;
  display: grid;
  place-items: center;
}
.box {
  text-align: center;
  padding: 36px 48px;
  border: 1px dashed var(--tc-border-strong);
  border-radius: 14px;
  background: #fff;
}
h2 {
  margin: 0 0 8px;
  font-size: 16px;
  color: var(--tc-text-secondary);
}
p {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--tc-text-muted);
}
</style>
