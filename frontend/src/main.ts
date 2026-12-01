import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import { setupDirectives } from './directives/perm'
import './styles/index.css'

/**
 * 应用入口：装配 Pinia、Router、Element Plus、全局指令。
 *
 * 顺序有讲究：Pinia 必须在 router 之前，因为路由守卫里用到了 store。
 */
const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

// v-perm：按钮级权限控制
setupDirectives(app)

app.mount('#app')
