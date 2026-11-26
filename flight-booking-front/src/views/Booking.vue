<template>
  <div>
    <NavBar />
    <main class="page-container booking-page">
      <BookingSteps :current="2" />
      <el-button text class="back-action" @click="goBack">
        <el-icon><ArrowLeft /></el-icon> {{ t('返回航班') }}
      </el-button>
      <header class="booking-header">
        <h1>{{ t('乘机人信息') }}</h1>
        <p>{{ t('请按出行证件填写姓名与证件号码。') }}</p>
      </header>

      <el-skeleton :loading="loading" animated>
        <template #template>
          <el-skeleton-item variant="card" style="height: 280px" />
        </template>
        <template #default>
          <section v-if="loadError" class="checkout-panel checkout-error" role="alert">
            <p>{{ t(loadError) }}</p>
            <el-button @click="fetchFlight">{{ t('重试') }}</el-button>
          </section>
          <div v-else class="booking-grid">
            <div class="booking-forms">
              <section class="checkout-panel">
                <h2>{{ t('选择舱位') }}</h2>
                <el-radio-group v-model="selectedCabin" class="cabin-choices" :aria-label="t('舱位')">
                  <el-radio-button v-for="cabin in cabins" :key="cabin.type" :value="cabin.type"
                    :disabled="!cabin.available">
                    <span class="cabin-option">
                      <strong>{{ t(cabin.name) }}</strong>
                      <b>¥{{ cabin.price }}</b>
                      <small>{{ cabin.available ? t('余 {count} 座', { count: cabin.available }) : t('已售罄') }}</small>
                    </span>
                  </el-radio-button>
                </el-radio-group>
              </section>

              <section class="checkout-panel">
                <div class="card-header">
                  <h2>{{ t('证件资料') }}</h2>
                  <el-button type="primary" text @click="addPassenger">{{ t('+ 添加乘机人') }}</el-button>
                </div>
                <div v-for="(p, index) in passengers" :key="index" class="passenger-card">
                  <div class="passenger-title">
                    <h3>{{ t('乘机人 {number}', { number: index + 1 }) }}</h3>
                    <el-select v-model="p.type" class="passenger-type" :aria-label="t('乘机人 {number} 类型', { number: index + 1 })">
                      <el-option :label="t('成人')" value="adult" />
                      <el-option :label="t('儿童 (2-12岁)')" value="child" />
                      <el-option :label="t('婴儿 (<2岁)')" value="infant" />
                    </el-select>
                    <el-button v-if="passengers.length > 1" type="danger" text @click="removePassenger(index)">
                      <el-icon><Delete /></el-icon> {{ t('移除') }}
                    </el-button>
                  </div>
                  <el-form class="checkout-form" label-position="top" :model="p" :rules="passengerRules"
                    :ref="el => setPassengerRef(el, index)">
                    <el-form-item :label="t('姓名')" prop="name">
                      <el-input v-model="p.name" :placeholder="t('请输入姓名')" autocomplete="off" />
                      <template #error="{ error }"><span class="el-form-item__error">{{ t(error) }}</span></template>
                    </el-form-item>
                    <el-form-item :label="t('证件类型')" prop="idType">
                      <el-select v-model="p.idType">
                        <el-option :label="t('身份证')" value="idcard" />
                        <el-option :label="t('护照')" value="passport" />
                      </el-select>
                      <template #error="{ error }"><span class="el-form-item__error">{{ t(error) }}</span></template>
                    </el-form-item>
                    <el-form-item :label="t('证件号')" prop="idNumber">
                      <el-input v-model="p.idNumber" :placeholder="t('请输入证件号码')" autocomplete="off" />
                      <template #error="{ error }"><span class="el-form-item__error">{{ t(error) }}</span></template>
                    </el-form-item>
                  </el-form>
                  <p v-if="p.type !== 'adult'" class="family-help">
                    {{ t('将自动与乘机人 {number} 关联，优先分配相邻座位。', { number: findAdultIndex(index) }) }}
                  </p>
                </div>
              </section>

              <section class="checkout-panel">
                <h2>{{ t('联系人信息') }}</h2>
                <el-form class="checkout-form contact-form" label-position="top" :model="contact" :rules="contactRules"
                  ref="contactRef">
                  <el-form-item :label="t('联系人')" prop="name">
                    <el-input v-model="contact.name" :placeholder="t('姓名')" autocomplete="name" />
                    <template #error="{ error }"><span class="el-form-item__error">{{ t(error) }}</span></template>
                  </el-form-item>
                  <el-form-item :label="t('手机号')" prop="phone">
                    <el-input v-model="contact.phone" :placeholder="t('手机号')" autocomplete="tel" inputmode="tel" />
                    <template #error="{ error }"><span class="el-form-item__error">{{ t(error) }}</span></template>
                  </el-form-item>
                  <el-form-item :label="t('邮箱')" prop="email">
                    <el-input v-model="contact.email" :placeholder="t('邮箱')" autocomplete="email" inputmode="email" />
                    <template #error="{ error }"><span class="el-form-item__error">{{ t(error) }}</span></template>
                  </el-form-item>
                </el-form>
              </section>
            </div>

            <aside class="checkout-panel booking-summary" :aria-label="t('行程与价格')">
              <h2>{{ t('行程摘要') }}</h2>
              <p class="flight-number">{{ place(flight.airlineName || flight.airline) }} {{ flight.flightNo }}</p>
              <div class="summary-route">
                <strong>{{ place(flight.departure) }}</strong><span aria-hidden="true">→</span><strong>{{ place(flight.destination) }}</strong>
              </div>
              <dl class="summary-times">
                <div><dt>{{ t('出发') }}</dt><dd>{{ displayTime(flight.departureTime) }}</dd></div>
                <div><dt>{{ t('到达') }}</dt><dd>{{ displayTime(flight.arrivalTime) }}</dd></div>
                <div v-if="flight.duration"><dt>{{ t('飞行时长') }}</dt><dd>{{ formatDuration(flight.duration) }}</dd></div>
              </dl>
              <div class="price-detail">
                <div class="price-row" v-for="(p, i) in passengers" :key="i">
                  <span>{{ t('乘机人 {number}', { number: i + 1 }) }} · {{ typeLabel(p.type) }}</span>
                  <span>¥{{ getPassengerPrice(p.type) }}</span>
                </div>
                <div class="price-row total">
                  <span>{{ t('预估总价') }}</span><strong>¥{{ totalPrice }}</strong>
                </div>
              </div>
              <p v-if="!canContinue" class="availability-note">{{ t('当前舱位余座不足，请更换舱位或调整乘机人数。') }}</p>
              <el-button class="booking-cta" type="primary" size="large" @click="handleSubmit"
                :loading="submitting" :disabled="!canContinue">
                {{ t('提交订单并选择座位') }}
              </el-button>
            </aside>
          </div>
        </template>
      </el-skeleton>
    </main>
  </div>
</template>


<script setup>
import { t, place } from '@/i18n'
/**
 * Booking.vue - 机票预订页面
 *
 * 【功能描述】
 * 完成航班预订的核心流程，包括：
 * - 舱位选择：经济舱（基准价）、超级经济舱（基准价×1.5）、商务舱（基准价×2.5）
 * - 乘机人信息填写：支持成人/儿童/婴儿三种类型，最多5人，儿童半价、婴儿一折
 * - 儿童/婴儿自动关联成人：向前或向后查找最近的成人，优先分配相邻座位
 * - 联系人信息填写：姓名、手机号（正则校验）、邮箱
 * - 价格实时计算：根据舱位和乘机人类型动态计算总价
 * - 表单缓存：通过 localStorage 缓存填写内容，从选座页返回时自动恢复
 * - 提交流程：表单验证通过后暂存订单数据到 sessionStorage，跳转选座页
 *
 * 【页面路由】
 * 路径：/booking/:flightId
 * 入参：route.params.flightId（航班ID）
 * 跳转：提交后跳转 /seat-select/:flightId?from=booking
 */
import { ref, reactive, computed, onMounted, watch, watchEffect } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Delete } from '@element-plus/icons-vue'
import BookingSteps from '@/components/BookingSteps.vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

/** 当前路由实例 */
const route = useRoute()
/** 路由器实例 */
const router = useRouter()
function goBack() {
  if (route.query.search) {
    router.push({ name: 'FlightSearch', query: { search: route.query.search } })
  } else {
    router.back()
  }
}
/** 页面加载状态，控制骨架屏显示 */
const loading = ref(true)
const loadError = ref('')
/** 订单提交中状态，防止重复提交 */
const submitting = ref(false)
/** 航班基础信息，从后端获取 */
const flight = ref({})

// ==================== 舱位相关数据 ====================

/** 当前选中的舱位类型：'economy' | 'premium' | 'business' */
const selectedCabin = ref('economy')
/**
 * 三种舱位数据
 * type: 舱位类型标识
 * name: 显示名称
 * price: 单价（经济舱=基准价，超级经济舱=基准价×1.5，商务舱=基准价×2.5）
 * available: 剩余座位数（按比例递减：经济舱 base-20，超级经济舱 base/3，商务舱 base/5）
 */
const cabins = ref([
  { type: 'economy', name: '经济舱', price: 0, available: 0 },
  { type: 'premium', name: '超级经济舱', price: 0, available: 0 },
  { type: 'business', name: '商务舱', price: 0, available: 0 }
])

/**
 * 计算属性：当前选中舱位的单价
 * @returns {number} 舱位单价，未找到时返回 0
 */
const currentCabinPrice = computed(() => {
  const c = cabins.value.find(c => c.type === selectedCabin.value)
  return c ? c.price : 0
})
const canContinue = computed(() => {
  const cabin = cabins.value.find(c => c.type === selectedCabin.value)
  return (cabin?.available || 0) >= passengers.value.length
})

// ==================== 乘机人相关数据 ====================

/** 乘机人列表，默认包含一位成人 */
const passengers = ref([makePassenger()])
/** 乘机人表单引用数组，用于表单验证 */
const passengerRefs = ref([])

/** 联系人信息，使用 reactive 实现双向绑定 */
const contact = reactive({ name: '', phone: '', email: '' })
/** 联系人表单引用 */
const contactRef = ref(null)
/** 表单初始化完成标记，初始完成前不触发缓存保存 */
const initialized = ref(false)

// ==================== 表单验证规则 ====================

/** 乘机人表单验证规则 */
const passengerRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  idType: [{ required: true, message: '请选择证件类型', trigger: 'change' }],
  idNumber: [{ required: true, message: '请输入证件号', trigger: 'blur' }]
}

/** 联系人表单验证规则（含手机号正则：1开头、第二位3-9、后续9位数字） */
const contactRules = {
  name: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

/**
 * 组件挂载后的初始化逻辑
 *
 * 流程：
 * 1. 检查是否从选座页面返回（sessionStorage 标记）
 * 2. 若返回则恢复表单缓存，否则清除旧缓存
 * 3. 获取航班详情和座位图
 */
onMounted(async () => {
  // 检查是否是从选座页面返回，若是则恢复表单缓存
  const isReturningFromSeatSelect = sessionStorage.getItem('returningFromSeatSelect') === 'true'
  if (isReturningFromSeatSelect) {
    sessionStorage.removeItem('returningFromSeatSelect')
    loadFormCache()
  } else {
    clearFormCache()
    applySearchPreferences()
  }
  // 标记初始化完成，之后 watchEffect 才会触发缓存保存
  initialized.value = true
  await fetchFlight()
})

async function fetchFlight() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await request.get(`/flight/${route.params.flightId}`)
    if (!res.data?.id) throw new Error('航班不可用')
    const seatMap = await request.get(`/flight/${res.data.id}/seats`)
    flight.value = res.data
    const base = res.data.price
    const availableByCabin = Object.fromEntries((seatMap.data?.cabins || []).map(cabin => [
      cabin.type,
      cabin.rows.flatMap(row => row.seats).filter(seat => seat.status === 'available').length
    ]))
    cabins.value = [
      { type: 'economy', name: '经济舱', price: base, available: availableByCabin.economy || 0 },
      { type: 'premium', name: '超级经济舱', price: Math.round(base * 1.5), available: availableByCabin.premium || 0 },
      { type: 'business', name: '商务舱', price: Math.round(base * 2.5), available: availableByCabin.business || 0 }
    ]
    const availableCabin = cabins.value.find(cabin => cabin.available >= passengers.value.length)
    if (!canContinue.value && availableCabin) selectedCabin.value = availableCabin.type
  } catch (e) {
    loadError.value = '无法载入航班或座位信息。'
  } finally {
    loading.value = false
  }
}

function makePassenger(type = 'adult') {
  return { name: '', idType: 'idcard', idNumber: '', type }
}

function applySearchPreferences() {
  if (cabins.value.some(cabin => cabin.type === route.query.cabin)) {
    selectedCabin.value = route.query.cabin
  }
  if (typeof route.query.travellers !== 'string') return
  try {
    const { adults, children, infants } = JSON.parse(route.query.travellers)
    const counts = [adults, children, infants]
    if (!counts.every(count => Number.isInteger(count) && count >= 0) ||
      adults === 0 || counts.reduce((total, count) => total + count, 0) > 5) return
    passengers.value = ['adult', 'child', 'infant'].flatMap((type, index) =>
      Array.from({ length: counts[index] }, () => makePassenger(type)))
  } catch {
    // 保留默认的一位成人。
  }
}

// ==================== 表单缓存逻辑 ====================

/**
 * 生成表单缓存的 localStorage 键名
 * 每趟航班独立缓存，避免不同航班数据混淆
 * @returns {string} 缓存键名，格式为 "booking_form_{flightId}"
 */
function getCacheKey() {
  return `booking_form_${route.params.flightId}`
}

/**
 * 从 localStorage 恢复表单缓存
 * 恢复内容：已选舱位、乘机人列表、联系人信息
 */
function loadFormCache() {
  const cached = localStorage.getItem(getCacheKey())
  if (cached) {
    try {
      const data = JSON.parse(cached)
      if (data.selectedCabin) selectedCabin.value = data.selectedCabin
      if (data.passengers) passengers.value = data.passengers
      if (data.contact) Object.assign(contact, data.contact)
    } catch (e) {
      console.error('加载表单缓存失败', e)
    }
  }
}

/**
 * 将当前表单数据保存到 localStorage
 * 保存内容：已选舱位、乘机人列表、联系人信息
 */
function saveFormCache() {
  const data = {
    selectedCabin: selectedCabin.value,
    passengers: passengers.value,
    contact: contact
  }
  localStorage.setItem(getCacheKey(), JSON.stringify(data))
}

/**
 * 清除当前航班的表单缓存
 */
function clearFormCache() {
  localStorage.removeItem(getCacheKey())
}

/**
 * watchEffect：监听所有响应式依赖变化，自动保存表单缓存
 * 仅在初始化完成后（initialized=true）才执行保存，避免覆盖旧数据
 */
watchEffect(() => {
  if (initialized.value) {
    saveFormCache()
  }
})

/**
 * 保存乘机人表单引用，用于后续表单验证
 * @param {object} el - 表单组件实例
 * @param {number} index - 乘机人在列表中的索引
 */
function setPassengerRef(el, index) {
  if (el) passengerRefs.value[index] = el
}

/**
 * 添加一位乘机人，最多5位
 * 超出限制时弹出警告提示
 */
function addPassenger() {
  if (passengers.value.length >= 5) {
    ElMessage.warning(t('最多添加5位乘机人'))
    return
  }
  passengers.value.push(makePassenger())
}

/**
 * 移除指定位置的乘机人
 * @param {number} index - 要移除的乘机人索引
 */
function removePassenger(index) {
  passengers.value.splice(index, 1)
}

/**
 * 查找与儿童/婴儿关联的最近成人乘机人序号（1-based）
 *
 * 查找逻辑：
 * 1. 向前查找：从当前索引向前遍历，找到最近的成人
 * 2. 向后查找：若前面没有，则向后遍历
 * 3. 都找不到时返回 "—"
 *
 * @param {number} childIndex - 儿童/婴儿乘机人的索引
 * @returns {number|string} 关联成人的序号（1-based），或 "—"
 */
function findAdultIndex(childIndex) {
  // 向前查找最近的成人
  for (let i = childIndex - 1; i >= 0; i--) {
    if (passengers.value[i].type === 'adult') return i + 1
  }
  // 向后查找
  for (let i = childIndex + 1; i < passengers.value.length; i++) {
    if (passengers.value[i].type === 'adult') return i + 1
  }
  return '—'
}

/**
 * 将乘机人类型标识转换为中文标签
 * @param {string} type - 类型标识：'adult' | 'child' | 'infant'
 * @returns {string} 中文标签
 */
function typeLabel(type) {
  const map = { adult: '成人', child: '儿童', infant: '婴儿' }
  return t(map[type] || type)
}

/**
 * 计算单个乘机人的票价
 *
 * 计价规则：
 * - 成人（adult）：舱位全价
 * - 儿童（child）：舱位半价（×0.5）
 * - 婴儿（infant）：舱位一折（×0.1）
 *
 * @param {string} type - 乘机人类型
 * @returns {number} 该乘机人的票价（四舍五入取整）
 */
function getPassengerPrice(type) {
  const base = currentCabinPrice.value
  if (type === 'child') return Math.round(base * 0.5)
  if (type === 'infant') return Math.round(base * 0.1)
  return base
}

/**
 * 计算属性：所有乘机人票价之和
 * @returns {number} 订单总价
 */
const totalPrice = computed(() => {
  return passengers.value.reduce((sum, p) => sum + getPassengerPrice(p.type), 0)
})

/**
 * 提交订单
 *
 * 流程：
 * 1. 逐项验证所有乘机人表单（姓名、证件类型、证件号）
 * 2. 验证联系人表单（姓名、手机号格式、邮箱格式）
 * 3. 暂存订单数据到 sessionStorage（此时不创建订单，选座后统一创建）
 * 4. 跳转到选座页面
 */
async function handleSubmit() {
  if (!canContinue.value) return
  // 验证乘机人表单
  for (let i = 0; i < passengers.value.length; i++) {
    const valid = await passengerRefs.value[i]?.validate().catch(() => false)
    if (!valid) {
      ElMessage.warning(t('请完善乘机人 {number} 的信息', { number: i + 1 }))
      return
    }
  }
  // 验证联系人
  const contactValid = await contactRef.value?.validate().catch(() => false)
  if (!contactValid) return

  // 暂存订单数据到sessionStorage，不创建订单（选座完成后统一创建）
  const bookingData = {
    flightId: flight.value.id,
    cabin: selectedCabin.value,
    passengers: passengers.value,
    contact,
    totalPrice: totalPrice.value
  }
  sessionStorage.setItem('bookingData', JSON.stringify(bookingData))

  ElMessage.success(t('请选择座位'))
  router.push({ path: `/seat-select/${flight.value.id}`, query: { from: 'booking' } })
}

/**
 * 格式化飞行时长
 * 将分钟数转换为 "X小时Y分" 的友好格式
 * @param {number} minutes - 飞行时长（分钟）
 * @returns {string} 格式化后的时长字符串
 */
function formatDuration(minutes) {
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return m > 0 ? t('{hours}小时{minutes}分', { hours: h, minutes: m }) : t('{hours}小时', { hours: h })
}

function displayTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}
</script>

<style scoped>
.booking-page {
  --form-gap: clamp(14px, 2.5vw, 24px);
  padding-top: clamp(16px, 3vw, 36px);
  padding-bottom: 80px;
}
.back-action { padding-inline: 0; min-height: 44px; color: var(--av-text, #667085); }
.booking-header { margin: 6px 0 24px; }
.booking-header h1 { color: var(--av-ink, #111827); font-size: clamp(25px, 4vw, 36px); }
.booking-header p { margin-top: 7px; color: var(--av-text, #667085); }
.booking-grid {
  display: grid;
  gap: var(--form-gap);
  grid-template-columns: minmax(0, 1fr) minmax(260px, .48fr);
  align-items: start;
}
.booking-forms { display: grid; gap: var(--form-gap); min-width: 0; }
.checkout-panel {
  min-width: 0;
  padding: clamp(16px, 3vw, 26px);
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 20px);
  background: #fff;
}
.checkout-panel h2 { margin-bottom: 14px; color: var(--av-ink, #111827); font-size: 19px; }
.checkout-error { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.card-header { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 12px; }
.card-header h2 { margin-bottom: 0; }
.card-header :deep(.el-button) { min-height: 44px; }
.cabin-choices { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
.cabin-choices :deep(.el-radio-button__inner) {
  width: 100%;
  min-height: 80px;
  height: 100%;
  padding: 10px 4px;
  border: 1px solid var(--av-border, #e6eaf2) !important;
  border-radius: 10px !important;
  box-shadow: none !important;
  white-space: normal;
}
.cabin-choices :deep(.is-active .el-radio-button__inner) {
  background: #eef2ff;
  color: #2c48b2;
  border-color: var(--av-blue, #3867ff) !important;
}
.cabin-option { display: grid; gap: 6px; font-size: 13px; }
.cabin-option b { font-size: 17px; font-variant-numeric: tabular-nums; }
.cabin-option small { font-size: 12px; }
.passenger-card + .passenger-card { margin-top: 22px; padding-top: 18px; border-top: 1px solid var(--av-border, #e6eaf2); }
.passenger-title { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; margin-bottom: 13px; }
.passenger-title h3 { font-size: 15px; }
.passenger-type { width: 132px; }
.checkout-form { display: grid; grid-template-columns: 1fr 1fr 1.25fr; gap: 0 12px; }
.checkout-form :deep(.el-form-item) { min-width: 0; }
.checkout-form :deep(.el-input__wrapper), .checkout-form :deep(.el-select__wrapper),
.passenger-type :deep(.el-select__wrapper) { min-height: 44px; }
.family-help { color: #895711; font-size: 13px; }
.booking-summary { position: sticky; top: 84px; }
.flight-number { font-size: 14px; color: var(--av-text, #667085); }
.summary-route {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin: 10px 0 16px;
  color: var(--av-ink, #111827);
  font-size: 21px;
}
.summary-route span { color: var(--av-blue, #3867ff); }
.summary-times > div, .price-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 5px 0;
  color: var(--av-text, #667085);
  font-size: 14px;
}
.summary-times dd { margin: 0; text-align: right; color: var(--av-ink, #111827); }
.price-detail { margin-top: 16px; padding-top: 12px; border-top: 1px solid var(--av-border, #e6eaf2); }
.price-row.total { align-items: baseline; color: var(--av-ink, #111827); font-weight: 600; }
.price-row strong { color: #2c48b2; font-size: 27px; font-variant-numeric: tabular-nums; }
.availability-note { margin-top: 8px; color: #895711; font-size: 13px; }
.booking-cta { width: 100%; margin-top: 16px; min-height: 46px; }
.booking-cta:not(:disabled) { background: var(--av-cta, #3867ff); border-color: transparent; }

@media (max-width: 820px) {
  .booking-grid { grid-template-columns: minmax(0, 1fr); }
  .booking-summary { position: static; }
}
@media (max-width: 540px) {
  .booking-page { padding-inline: 16px; }
  .checkout-form { grid-template-columns: 1fr; }
}
</style>
