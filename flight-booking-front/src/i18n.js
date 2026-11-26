import { ref } from 'vue'
import common from './locales/common'
import search from './locales/search'
import booking from './locales/booking'
import admin from './locales/admin'

const english = Object.assign(Object.create(null), common, search, booking, admin)
const preferenceKey = 'aerova.locale'
let initial = 'zh-CN'
try {
  if (localStorage.getItem(preferenceKey) === 'en') initial = 'en'
} catch { /* Storage can be disabled by the browser. */ }
export const locale = ref(initial)

export function setLocale(value) {
  if (value !== 'zh-CN' && value !== 'en') return
  locale.value = value
  try { localStorage.setItem(preferenceKey, value) } catch { /* Keep the in-memory choice. */ }
}

export function t(key, params) {
  if (typeof key !== 'string') return key
  const message = locale.value === 'en' ? english[key] ?? key : key
  if (!params) return message
  return message.replace(/\{(\w+)\}/g, (token, name) => params[name] ?? token)
}

// API city names are canonical Chinese strings. Localize only their display.
export const place = t
