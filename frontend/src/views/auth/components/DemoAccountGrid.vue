<template>
  <section class="demo-panel" aria-label="演示账号">
    <div class="demo-heading">
      <div>
        <p class="eyebrow">DEMO ACCESS</p>
        <h2>选择身份，直接进入</h2>
      </div>
      <span class="shortcut">无需输入</span>
    </div>

    <div class="demo-grid">
      <button
        v-for="item in demoAccounts"
        :key="item.id"
        type="button"
        class="demo-item"
        :class="{ active: loadingId === item.id }"
        :disabled="disabled"
        :aria-label="`以${item.role}身份进入`"
        @click="emit('select', item)"
      >
        <span class="role-line">
          <strong>{{ item.role }}</strong>
          <small>{{ item.name }}</small>
        </span>
        <span class="account">{{ item.account }}</span>
        <span class="bottom-line">
          <span>{{ item.summary }}</span>
          <b>{{ loadingId === item.id ? '登录中…' : '进入 →' }}</b>
        </span>
      </button>
    </div>

    <p class="password-note">演示密码 <code>{{ DEMO_PASSWORD }}</code> · 仅用于本地演示</p>
  </section>
</template>

<script setup lang="ts">
import { DEMO_PASSWORD, demoAccounts, type DemoAccount } from '../demoAccounts'

defineProps<{
  loadingId?: string
  disabled?: boolean
}>()

const emit = defineEmits<{
  select: [account: DemoAccount]
}>()
</script>

<style scoped>
.demo-panel {
  min-width: 0;
}
.demo-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}
.eyebrow {
  margin: 0 0 5px;
  color: #0f766e;
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.14em;
}
h2 {
  margin: 0;
  color: #172033;
  font-size: 17px;
  font-weight: 600;
  letter-spacing: -0.02em;
}
.shortcut {
  padding-top: 4px;
  color: #94a3b8;
  font-size: 11px;
  white-space: nowrap;
}
.demo-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
.demo-item {
  min-width: 0;
  padding: 13px 14px 12px;
  border: 1px solid #e2e8f0;
  border-radius: 7px;
  background: #fff;
  color: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 180ms ease, background-color 180ms ease, transform 180ms ease;
}
.demo-item:hover:not(:disabled) {
  border-color: #99c9c3;
  background: #f4faf9;
  transform: translateY(-1px);
}
.demo-item:active:not(:disabled) {
  transform: scale(0.985);
}
.demo-item:focus-visible {
  outline: 3px solid rgba(15, 118, 110, 0.2);
  outline-offset: 2px;
}
.demo-item:disabled {
  cursor: wait;
  opacity: 0.58;
}
.demo-item.active {
  border-color: #0f766e;
  background: #f0fdfa;
  opacity: 1;
}
.role-line,
.bottom-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
strong {
  color: #1e293b;
  font-size: 13px;
  font-weight: 600;
}
small {
  color: #64748b;
  font-size: 10px;
  font-weight: 500;
  white-space: nowrap;
}
.account {
  display: block;
  overflow: hidden;
  margin: 6px 0 10px;
  color: #64748b;
  font-family: Consolas, monospace;
  font-size: 10px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bottom-line {
  color: #94a3b8;
  font-size: 10px;
  line-height: 1.4;
}
.bottom-line > span {
  min-width: 0;
}
b {
  flex: none;
  color: #0f766e;
  font-size: 11px;
  font-weight: 600;
}
.password-note {
  margin: 14px 0 0;
  color: #94a3b8;
  font-size: 11px;
  text-align: center;
}
code {
  color: #475569;
  font-family: Consolas, monospace;
}
@media (max-width: 520px) {
  .demo-grid {
    grid-template-columns: 1fr;
  }
}
@media (prefers-reduced-motion: reduce) {
  .demo-item {
    transition: none;
  }
}
</style>
