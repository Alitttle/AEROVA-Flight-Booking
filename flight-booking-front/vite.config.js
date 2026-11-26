/**
 * vite.config.js - Vite 构建工具配置文件
 *
 * 功能说明：
 * - 配置 Vite 作为 Vue 3 项目的构建和开发工具
 * - 使用 @vitejs/plugin-vue 插件支持 .vue 单文件组件
 * - 配置路径别名 @ 指向 src 目录，导入时可用 @/ 代替 ../../ 等相对路径
 * - 开发服务器配置：端口 5173，代理 /api 请求到后端 8080 端口（解决跨域）
 */
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

// Vite 配置文档：https://vite.dev/config/
export default defineConfig(({ mode }) => ({
  plugins: [vue()],   // 启用 Vue 单文件组件编译插件

  // 路径解析配置
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src')  // 将 @ 映射到项目 src 目录的绝对路径
    }
  },

  // 开发服务器配置
  server: {
    port: mode === 'demo' ? 5174 : 5173,
    host: mode === 'demo' ? '127.0.0.1' : true,
    strictPort: mode === 'demo',

    // 代理配置：解决前后端分离开发时的跨域问题
    proxy: {
      '/api': {
        target: mode === 'demo' ? 'http://127.0.0.1:8081' : 'http://localhost:8080',
        changeOrigin: true                // 修改请求头中的 origin 为目标地址，避免后端 CORS 校验
      }
    }
  }
}))
