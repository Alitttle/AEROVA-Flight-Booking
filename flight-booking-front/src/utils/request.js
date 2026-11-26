/**
 * utils/request.js - Axios 请求封装模块
 *
 * 功能说明：
 * - 基于 Axios 创建统一的 HTTP 请求实例
 * - 配置 baseURL 为 /api，请求超时 10 秒
 * - 请求拦截器：自动在请求头附加 Bearer Token（从 localStorage 读取）
 * - 响应拦截器：统一处理业务错误码（code !== 200）、网络异常、Token 过期（403）
 * - 所有后端接口通过此模块调用，实现请求/响应逻辑的集中管理
 */
import axios from 'axios'
import { ElMessage } from 'element-plus'
import { locale, t } from '@/i18n'

export function apiError(message, fallback = '请求失败') {
  if (!message) return t(fallback)
  if (message === 'Network Error' || /^timeout of \d+ms exceeded$/.test(message)) return t('暂时无法连接服务，请稍后重试。')
  const http = /^Request failed with status code (\d+)$/.exec(message)
  if (http) return t('请求失败（{status}），请稍后重试。', { status: http[1] })
  if (locale.value !== 'en') return message
  const translated = t(message)
  if (translated !== message) return translated
  const seat = /^座位 (\S+) (正在被其他人选择，请重新选择|已被抢走|并发冲突，请重试)$/.exec(message)
  if (seat) return t('座位 {seat} 暂时不可选，请重新选择。', { seat: seat[1] })
  const status = /^(?:当前订单状态：|订单状态异常，当前状态：)([^，]+)(?:，不可(?:退票|改签))?$/.exec(message)
  if (status) return t('订单当前状态为 {status}，无法执行此操作。', { status: t(status[1]) })
  return /[\u3400-\u9fff]/.test(message) ? t(fallback) : message
}

// 创建 Axios 实例，设置基础配置
const request = axios.create({
  baseURL: '/api',       // 所有请求自动拼接 /api 前缀，通过 vite proxy 转发到后端
  timeout: 10000         // 请求超时时间：10 秒
})

/**
 * 请求拦截器
 * - 在请求发送前执行
 * - 从 localStorage 获取 token，若存在则添加到 Authorization 请求头
 * - Token 格式为 Bearer Token（JWT 标准格式）
 */
request.interceptors.request.use(
  config => {
    config.headers['Accept-Language'] = locale.value
    const token = localStorage.getItem('token')
    if (token) {
      // 将 JWT token 附加到请求头，后端通过此头验证用户身份
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  error => Promise.reject(error) // 请求配置错误，直接抛出
)

/**
 * 响应拦截器
 * - 在响应返回后、业务代码处理前执行
 * - 第一层判断：检查业务状态码（res.code），非 200 表示业务异常，弹出错误提示
 * - 第二层判断：检查 HTTP 状态码，403 表示 Token 过期或权限不足，清除登录态并跳转
 * - 其他错误（网络断开、超时等）统一弹出"网络错误"提示
 */
request.interceptors.response.use(
  response => {
    const res = response.data
    // 业务状态码非 200 时，视为请求失败
    if (res.code !== 200) {
      ElMessage.error(apiError(res.message))
      return Promise.reject(Object.assign(new Error(res.message || '请求失败'), { code: res.code }))
    }
    // 业务正常，返回解包后的数据
    return res
  },
  error => {
    // HTTP 状态码 403：登录凭证过期或无权限访问
    if (error.response && error.response.status === 403) {
      ElMessage.error(t('登录已过期，请重新登录'))
      // 清除本地存储的登录状态
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      // 强制跳转到登录页
      window.location.href = '/login'
      return Promise.reject(error)
    }
    // 其他网络异常：超时、断网、服务器错误等
    ElMessage.error(error.response ? t('请求失败（{status}），请稍后重试。', { status: error.response.status }) : t('暂时无法连接服务，请稍后重试。'))
    return Promise.reject(error)
  }
)

export default request
