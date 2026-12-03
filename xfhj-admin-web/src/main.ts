import { createApp } from 'vue'
import { createPinia } from 'pinia'
import Antd from 'ant-design-vue'
import 'ant-design-vue/dist/reset.css'

import App from './App.vue'
import router from './router'
import { permission } from './directives/permission'
import './styles/main.less'

// 演示装配（mock adapter / 水印 / 预填）不在业务源码里：demo 构建时由
// vite.config.ts 的 xf-demo-boot 插件注入，真实构建完全不引用 demo/ 目录
const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(Antd)
app.directive('permission', permission)

app.mount('#app')
