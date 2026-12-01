import type { App, Directive, DirectiveBinding } from 'vue'
import { usePermissionStore } from '@/stores/permission'

/**
 * v-perm：按钮级权限控制。
 *
 * 用法：
 *   <el-button v-perm="'project:task:verify'">验收</el-button>
 *   <el-button v-perm="['team:billing:view', 'platform:order:view']">账单</el-button>  // 任一即可
 *
 * 语义：无权限时**把元素从 DOM 移除**，而不是隐藏（`display:none` 仍能被脚本触发点击）。
 *
 * 重要：这只是体验优化。接口必须有自己的权限校验，否则前端绕过就是越权。
 */
const perm: Directive = {
  mounted(el: HTMLElement, binding: DirectiveBinding<string | string[]>) {
    const store = usePermissionStore()
    const code = binding.value
    if (!code) return

    if (!store.hasPerm(code)) {
      el.parentNode?.removeChild(el)
    }
  }
}

/** 同时导出注册函数，main.ts 里一次性挂上 */
export function setupDirectives(app: App) {
  app.directive('perm', perm)
}

export default perm
