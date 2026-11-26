<template>
  <!-- 根路由视图：根据当前 URL 渲染匹配的页面组件 -->
  <router-view />
  <!-- AI 购票助手悬浮组件：管理后台页面不显示，避免与后台功能冲突 -->
  <ChatWidget v-if="!isAdminRoute" />
</template>

<script setup>
/**
 * App.vue - Vue 应用根组件
 *
 * 功能说明：
 * - 作为整个 SPA 的根容器，通过 <router-view /> 渲染当前路由匹配的页面组件
 * - 根据路由路径判断是否为管理后台页面（/admin 开头），决定是否展示 AI 聊天组件
 *   （管理后台页面不需要 AI 购票助手，避免干扰管理操作）
 */
import { computed, watchEffect } from 'vue'
import { locale, t } from '@/i18n'
import { useRoute } from 'vue-router'
import ChatWidget from '@/components/ChatWidget.vue'

const route = useRoute()
watchEffect(() => {
  document.documentElement.lang = locale.value
  document.title = route.meta.title ? `${t(route.meta.title)} · AEROVA` : `AEROVA · ${t('航班预订')}`
})

// 判断当前路由是否为管理后台页面（路径以 /admin 开头）
const isAdminRoute = computed(() => route.path.startsWith('/admin'))
</script>
