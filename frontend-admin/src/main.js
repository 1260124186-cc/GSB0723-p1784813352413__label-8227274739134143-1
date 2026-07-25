/**
 * 应用入口文件
 * 初始化Vue应用,配置路由、状态管理和UI组件库
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import './styles/index.scss'

// 创建Vue应用实例
const app = createApp(App)

// 注册所有 Element Plus 图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

// 使用Pinia状态管理
app.use(createPinia())

// 使用路由
app.use(router)

// 使用Element Plus,设置中文
app.use(ElementPlus, {
  locale: zhCn,
})

// 挂载应用
app.mount('#app')
