import { createApp } from 'vue'
import { createPinia } from 'pinia'
import Antd from 'ant-design-vue'
import 'ant-design-vue/dist/reset.css'

import App from './App.vue'
import router from './router'
import { permission } from './directives/permission'
import './styles/main.less'

// 构建期装配（请求接管 / 水印 / 预填）不在业务源码里：--mode demo 时由
// vite.config.ts 的 xf-demo-boot 插件注入，常规构建完全不引用 demo/ 目录
const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(Antd)
app.directive('permission', permission)

app.mount('#app')
