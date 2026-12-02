<template>
  <section class="demo-panel" aria-label="演示账号">
    <div class="demo-heading">
      <h2>演示身份</h2>
      <span class="shortcut">无需密码，直接进入</span>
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
        <span class="enter">
          {{ loadingId === item.id ? '登录中' : '进入' }}
          <svg viewBox="0 0 16 16" width="12" height="12" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true">
            <path d="M3 8h9M8.5 4.5 12 8l-3.5 3.5" />
          </svg>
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
  margin-bottom: 11px;
}

h2 {
  margin: 0;
  color: var(--tc-text);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.shortcut {
  color: var(--tc-text-muted);
  font-size: 11px;
  white-space: nowrap;
}

.demo-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.demo-item {
  position: relative;
  min-width: 0;
  min-height: 82px;
  padding: 11px 12px 10px;
  border: 1px solid var(--tc-border);
  border-radius: var(--tc-radius-sm);
  background: var(--tc-surface);
  color: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 160ms ease, background-color 160ms ease;
}

.demo-item:hover:not(:disabled) {
  border-color: #b2ccfb;
  background: var(--tc-surface-2);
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

.role-line {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding-right: 32px;
}

strong {
  color: var(--tc-text);
  font-size: 12.5px;
  font-weight: 600;
}

small {
  overflow: hidden;
  color: var(--tc-text-muted);
  font-size: 10.5px;
  font-weight: 400;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account {
  display: block;
  overflow: hidden;
  margin-top: 6px;
  color: var(--tc-text-muted);
  font-family: var(--tc-font-figure);
  font-size: 9.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.enter {
  position: absolute;
  right: 11px;
  bottom: 10px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--tc-primary);
  font-size: 10.5px;
  font-weight: 500;
}

.password-note {
  margin: 11px 0 0;
  color: var(--tc-text-muted);
  font-size: 10px;
  text-align: left;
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
