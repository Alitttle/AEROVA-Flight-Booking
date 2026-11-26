/**
 * stores/index.js - Pinia 状态管理入口文件
 *
 * 功能说明：
 * - 创建并导出 Pinia 实例，供 main.js 注册使用
 * - 所有 store 模块（如 user.js）均通过此实例统一管理
 * - Pinia 是 Vue 3 官方推荐的状态管理库，替代 Vuex
 */
import { createPinia } from 'pinia'

const pinia = createPinia()
export default pinia
