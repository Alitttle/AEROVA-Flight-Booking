/**
 * stores/user.js - 用户状态管理 Store
 *
 * 功能说明：
 * - 使用 Pinia 的 Composition API 风格（setup store）定义
 * - 管理用户登录状态：token（认证令牌）、userInfo（用户信息对象）
 * - 提供 login（登录）、register（注册）、logout（退出）三个核心方法
 * - 登录后 token 和 userInfo 持久化到 localStorage，页面刷新后状态不丢失
 * - 通过计算属性 isLoggedIn 和 isAdmin 方便组件判断登录态和角色
 */
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import request from '@/utils/request'

export const useUserStore = defineStore('user', () => {
  // 从 localStorage 初始化 token，确保刷新后保持登录状态
  const token = ref(localStorage.getItem('token') || '')
  // 从 localStorage 初始化用户信息，解析为对象或 null
  const userInfo = ref(JSON.parse(localStorage.getItem('userInfo') || 'null'))

  // 计算属性：是否已登录（token 非空即为已登录）
  const isLoggedIn = computed(() => !!token.value)
  // 计算属性：是否为管理员（通过 userInfo 中的 role 字段判断）
  const isAdmin = computed(() => userInfo.value?.role === 'admin')

  /**
   * 用户登录
   * - 调用 POST /user/login 接口
   * - 成功后保存 token 和 userInfo 到响应式状态及 localStorage
   * @param {string} username - 用户名
   * @param {string} password - 密码
   * @returns {Promise} 请求响应对象
   */
  async function login(username, password) {
    const res = await request.post('/user/login', { username, password })
    token.value = res.data.token
    userInfo.value = res.data.userInfo
    // 持久化存储，确保页面刷新后登录状态不丢失
    localStorage.setItem('token', res.data.token)
    localStorage.setItem('userInfo', JSON.stringify(res.data.userInfo))
    return res
  }

  /**
   * 用户注册
   * - 调用 POST /user/register 接口
   * @param {string} username - 用户名
   * @param {string} password - 密码
   * @param {string} phone - 手机号
   * @returns {Promise} 请求响应对象
   */
  async function register(username, password, phone) {
    const res = await request.post('/user/register', { username, password, phone })
    return res
  }

  /**
   * 退出登录
   * - 清空 token 和 userInfo 响应式状态
   * - 移除 localStorage 中的持久化数据
   */
  function logout() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  // 导出供组件使用的状态和方法
  return { token, userInfo, isLoggedIn, isAdmin, login, register, logout }
})
