<template>
  <div class="admin-layout">
    <!-- 顶部导航栏 -->
    <div class="admin-navbar">
      <div class="navbar-left">
        <span class="logo">{{ t('✈ 航班预订 · 管理后台') }}</span>
        <!-- 管理后台水平导航菜单：仪表盘、航班管理、订单管理、用户管理、数据报表 -->
        <el-menu
          :default-active="activeMenu"
          mode="horizontal"
          router
          :ellipsis="false"
          class="admin-menu"
        >
          <el-menu-item index="/admin/dashboard">
            <el-icon><DataAnalysis /></el-icon>
            <span>{{ t('仪表盘') }}</span>
          </el-menu-item>
          <el-menu-item index="/admin/flights">
            <el-icon><Promotion /></el-icon>
            <span>{{ t('航班管理') }}</span>
          </el-menu-item>
          <el-menu-item index="/admin/orders">
            <el-icon><Document /></el-icon>
            <span>{{ t('订单管理') }}</span>
          </el-menu-item>
          <el-menu-item index="/admin/users">
            <el-icon><User /></el-icon>
            <span>{{ t('用户管理') }}</span>
          </el-menu-item>
          <el-menu-item index="/admin/reports">
            <el-icon><TrendCharts /></el-icon>
            <span>{{ t('数据报表') }}</span>
          </el-menu-item>
        </el-menu>
      </div>
      <!-- 右侧用户信息与退出 -->
      <div class="navbar-right">
        <LanguageSwitch />
        <span class="welcome">{{ t('{name}，欢迎回来', { name: userStore.userInfo?.username }) }}</span>
        <el-button text @click="handleLogout">{{ t('退出登录') }}</el-button>
      </div>
    </div>

    <!-- 内容区域：通过 slot 插槽渲染子路由组件 -->
    <div class="admin-content">
      <slot />
    </div>
  </div>
</template>

<script setup>
import { t } from '@/i18n'
import LanguageSwitch from '@/components/LanguageSwitch.vue'
/**
 * AdminLayout - 管理后台通用布局组件
 *
 * 功能说明：
 * - 提供管理后台统一的顶部导航栏布局
 * - 顶部包含 Logo、五个管理功能模块的导航菜单（仪表盘/航班/订单/用户/报表）
 * - 右侧展示当前登录管理员用户名和退出登录按钮
 * - 使用 el-menu 的 router 模式，点击菜单项自动跳转对应路由
 * - 通过 <slot /> 插槽渲染子页面内容
 */
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// 根据当前路由路径计算激活的菜单项，使导航高亮与当前页面一致
const activeMenu = computed(() => route.path)

/**
 * 退出登录
 * - 清除 userStore 中的登录状态和本地存储
 * - 跳转到登录页
 */
function handleLogout() {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.admin-layout {
  min-height: 100vh;
  background: #f5f7fa;
}

.admin-navbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  padding: 0 20px;
  position: sticky;       /* 粘性定位，滚动时导航栏固定在顶部 */
  top: 0;
  z-index: 100;
}

.navbar-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.logo {
  font-size: 16px;
  font-weight: bold;
  color: #303133;
  white-space: nowrap;
  margin-right: 8px;
}

.admin-menu {
  border-bottom: none !important;
}
.admin-menu .el-menu-item {
  height: 56px;
  line-height: 56px;
}

.navbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.welcome {
  font-size: 13px;
  color: #909399;
}

.admin-content {
  padding: 20px;
  max-width: 1400px;
  margin: 0 auto;
}
@media (max-width: 1200px) {
  .admin-navbar {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 0 8px;
    padding: 8px 12px 0;
  }
  .navbar-left { display: contents; }
  .logo { grid-column: 1; grid-row: 1; }
  .navbar-right { grid-column: 2; grid-row: 1; }
  .admin-menu {
    grid-column: 1 / -1;
    grid-row: 2;
    min-width: 0;
    overflow-x: auto;
  }
  .admin-menu .el-menu-item { padding-inline: 12px; }
}
@media (max-width: 600px) {
  .welcome { display: none; }
  .logo { font-size: 14px; white-space: normal; }
  .navbar-right { gap: 4px; }
  .admin-content { padding: 12px; }
}
</style>
