<template>
  <section class="demo-panel" aria-label="演示账号">
    <div class="demo-heading">
      <h2>选择身份，直接进入</h2>
      <span class="shortcut">无需输入密码</span>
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
          <b>{{ loadingId === item.id ? '登录中…' : '进入' }}</b>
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
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

h2 {
  margin: 0;
  color: var(--tc-text);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.shortcut {
  color: var(--tc-text-muted);
  font-size: 12px;
  white-space: nowrap;
}

.demo-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
}

.demo-item {
  min-width: 0;
  padding: 13px 14px 12px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius-sm);
  background: var(--tc-surface);
  color: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 160ms ease, background-color 160ms ease, transform 160ms ease;
}

.demo-item:hover:not(:disabled) {
  border-color: var(--tc-border-strong);
  background: var(--tc-surface-2);
  transform: translateY(-1px);
}

.demo-item:active:not(:disabled) {
  transform: translateY(0);
}

.demo-item:focus-visible {
  outline: 2px solid var(--tc-focus);
  outline-offset: 2px;
}

.demo-item:disabled {
  cursor: wait;
  opacity: 0.58;
}

.demo-item.active {
  border-color: var(--tc-primary);
  background: var(--tc-primary-soft);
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
  color: var(--tc-text);
  font-size: 14px;
  font-weight: 600;
}

small {
  color: var(--tc-text-muted);
  font-size: 11.5px;
  font-weight: 500;
  white-space: nowrap;
}

.account {
  display: block;
  overflow: hidden;
  margin: 5px 0 10px;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bottom-line {
  color: var(--tc-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
}

.bottom-line > span {
  min-width: 0;
}

b {
  flex: none;
  color: var(--tc-primary);
  font-size: 12px;
  font-weight: 500;
}

.password-note {
  margin: 14px 0 0;
  color: var(--tc-text-muted);
  font-size: 11px;
  text-align: center;
}

code {
  color: var(--tc-text-secondary);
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
