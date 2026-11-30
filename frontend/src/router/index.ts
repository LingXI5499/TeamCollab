import { createRouter, createWebHistory } from 'vue-router'

// 路由骨架：按业务模块拆分，页面文件名必须体现作用（禁止 index.vue）
const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/workbench' },
    {
      path: '/workbench',
      name: 'WorkbenchHome',
      component: () => import('@/views/workbench/WorkbenchHome.vue')
    }
  ]
})

export default router
