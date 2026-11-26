/**
 * main.js - Vue 应用入口文件
 *
 * 功能说明：
 * - 创建 Vue 应用实例并挂载到 #app DOM 节点
 * - 注册全局插件：Vue Router（路由）、Pinia（状态管理）、Element Plus（UI 组件库）
 * - 全局注册所有 Element Plus 图标组件，无需按需导入
 */
import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import pinia from './stores'
import ElementPlus from 'element-plus'
import en from 'element-plus/es/locale/lang/en'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { locale } from './i18n'
import 'dayjs/locale/zh-cn'
import 'element-plus/dist/index.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import './styles/global.scss'
import './styles/aerova.css'

// 创建 Vue 应用实例
const app = createApp(App)

// 注册所有 Element Plus 图标为全局组件，在模板中可直接使用图标名称
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

// 按顺序注册插件
app.use(router)   // 路由插件
app.use(pinia)    // 状态管理插件
app.use(ElementPlus, { get locale() { return locale.value === 'en' ? en : zhCn } })
app.mount('#app') // 将应用挂载到 index.html 中 id="app" 的容器元素上
