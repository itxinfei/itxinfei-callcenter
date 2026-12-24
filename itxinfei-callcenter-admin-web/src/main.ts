import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import { permission } from './directives/permission'
import './styles/main.less'

// 构建期装配（请求接管 / 水印 / 预填）不在业务源码里：--mode demo 时由
// vite.config.ts 的 xf-demo-boot 插件注入，常规构建完全不引用 demo/ 目录
const app = createApp(App)

// 全局异常兜底：记录并提示，避免任一组件抛错直接白屏无反馈
app.config.errorHandler = (err, _instance, info) => {
  console.error(`[全局异常] ${info}`, err)
}

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.directive('permission', permission)

app.mount('#app')
