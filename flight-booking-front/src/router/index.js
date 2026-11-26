/**
 * router/index.js - Vue Router 路由配置文件
 *
 * 功能说明：
 * - 定义应用全部路由规则，采用 History 模式（无 URL 中的 # 号）
 * - 页面组件使用动态 import() 实现路由级懒加载，优化首屏加载速度
 * - 通过 meta 元信息标识页面标题、是否需要登录、是否需要管理员权限
 * - 全局路由守卫 beforeEach 实现登录鉴权和权限控制
 */
import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  // ---------- 前台页面 ----------
  {
    path: '/',
    name: 'Home',
    component: () => import('@/views/HomeView.vue'),
    meta: { title: '首页' }
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录' }           // 用户登录页面，无需鉴权
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { title: '注册' }           // 用户注册页面，无需鉴权
  },
  {
    path: '/flights',
    name: 'FlightSearch',
    component: () => import('@/views/FlightSearch.vue'),
    meta: { title: '航班查询' }       // 航班搜索与列表展示页面
  },
  {
    path: '/flight/:id',
    name: 'FlightDetail',
    component: () => import('@/views/FlightDetail.vue'),
    meta: { title: '航班详情' }       // 单个航班详细信息页面，路径参数 :id 为航班 ID
  },
  {
    path: '/booking/:flightId',
    name: 'Booking',
    component: () => import('@/views/Booking.vue'),
    meta: { title: '机票预订', requiresAuth: true }  // 预订页面，需登录，:flightId 为航班 ID
  },
  {
    path: '/seat-select/:orderId',
    name: 'SeatSelect',
    component: () => import('@/views/SeatSelect.vue'),
    meta: { title: '选择座位', requiresAuth: true }  // 在线选座页面，需登录，:orderId 为订单 ID
  },
  {
    path: '/payment/:orderId',
    name: 'Payment',
    component: () => import('@/views/Payment.vue'),
    meta: { title: '订单支付', requiresAuth: true }  // 支付页面，需登录，:orderId 为订单 ID
  },
  {
    path: '/booking-confirmation/:orderId',
    name: 'BookingConfirmation',
    component: () => import('../views/BookingConfirmation.vue'),
    meta: { title: '出票确认', requiresAuth: true }
  },
  {
    path: '/profile',
    name: 'UserProfile',
    component: () => import('../views/ProfileView.vue'),
    meta: { title: '个人资料', requiresAuth: true }
  },
  {
    path: '/my-orders',
    name: 'MyOrders',
    component: () => import('@/views/MyOrders.vue'),
    meta: { title: '我的订单', requiresAuth: true }  // 个人订单列表，需登录
  },
  {
    path: '/refund-change',
    name: 'RefundChange',
    component: () => import('@/views/RefundChange.vue'),
    meta: { title: '退改签', requiresAuth: true }    // 退票/改签功能页面，需登录
  },

  // ---------- 管理后台页面 ----------
  // /admin 根路径重定向到仪表盘
  {
    path: '/admin',
    redirect: '/admin/dashboard'
  },
  {
    path: '/admin/login',
    name: 'AdminLogin',
    component: () => import('@/views/admin/AdminLogin.vue'),
    meta: { title: '管理员登录' }     // 管理员独立登录页面，无需普通用户鉴权
  },
  {
    path: '/admin/dashboard',
    name: 'Dashboard',
    component: () => import('@/views/admin/Dashboard.vue'),
    meta: { title: '仪表盘', requiresAuth: true, requiresAdmin: true }  // 数据概览仪表盘，需管理员权限
  },
  {
    path: '/admin/flights',
    name: 'FlightMgr',
    component: () => import('@/views/admin/FlightMgr.vue'),
    meta: { title: '航班管理', requiresAuth: true, requiresAdmin: true }  // 航班增删改查管理
  },
  {
    path: '/admin/orders',
    name: 'OrderMgr',
    component: () => import('@/views/admin/OrderMgr.vue'),
    meta: { title: '订单管理', requiresAuth: true, requiresAdmin: true }  // 全部订单查看与管理
  },
  {
    path: '/admin/users',
    name: 'UserMgr',
    component: () => import('@/views/admin/UserMgr.vue'),
    meta: { title: '用户管理', requiresAuth: true, requiresAdmin: true }  // 用户账户管理
  },
  {
    path: '/admin/reports',
    name: 'Reports',
    component: () => import('@/views/admin/Reports.vue'),
    meta: { title: '数据报表', requiresAuth: true, requiresAdmin: true }  // 销售/运营数据报表
  }
]

// 创建路由实例，使用 HTML5 History 模式（URL 无 # 号，需后端配合配置回退）
const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, _from, savedPosition) {
    return savedPosition || (to.hash ? { el: to.hash, top: 90 } : { top: 0 })
  }
})

/**
 * 全局路由守卫 - beforeEach
 *
 * 在每次路由跳转前执行以下逻辑：
 * 1. 设置页面标题（document.title）
 * 2. 从 localStorage 读取 token 和用户信息，判断登录状态
 * 3. 若目标路由需要登录（requiresAuth）且未登录，重定向到登录页
 * 4. 若目标路由需要管理员权限（requiresAdmin）但用户角色非 admin，重定向到首页
 * 5. 其他情况放行
 */
router.beforeEach((to, from, next) => {
  // 从本地存储获取认证凭据和用户信息
  const token = localStorage.getItem('token')
  const userInfoStr = localStorage.getItem('userInfo')
  const userInfo = userInfoStr ? JSON.parse(userInfoStr) : null

  // 需要登录但未登录：重定向到登录页
  if (to.meta.requiresAuth && !token) {
    next(to.meta.requiresAdmin ? '/login' : { name: 'Login', query: { redirect: to.fullPath } })
    return
  }

  // 需要管理员权限但用户非管理员：重定向到首页
  if (to.meta.requiresAdmin && userInfo?.role !== 'admin') {
    next('/')
    return
  }

  // 放行
  next()
})

export default router
