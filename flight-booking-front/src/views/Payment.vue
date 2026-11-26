<template>
  <div>
    <NavBar />
    <main class="page-container payment-page">
      <BookingSteps :current="4" />
      <RouterLink class="back-action" to="/my-orders"><el-icon><ArrowLeft /></el-icon> {{ t('返回行程') }}</RouterLink>
      <header class="payment-header">
        <h1>{{ t('模拟支付') }}</h1>
        <p>{{ t('请核对行程、乘机人和订单金额。') }}</p>
      </header>

      <section v-if="loading" class="payment-panel" role="status">{{ t('正在读取订单…') }}</section>
      <section v-else-if="loadError" class="payment-panel payment-message" role="alert">
        <p>{{ t(loadError) }}</p>
        <el-button v-if="canRetry" @click="loadOrder">{{ t('重试') }}</el-button>
      </section>
      <div v-else-if="order" class="payment-layout">
        <section class="payment-panel" :aria-label="t('支付方式')">
          <h2>{{ t('支付方式') }}</h2>
          <div class="method">
            <span class="method-icon" aria-hidden="true"><el-icon><Tickets /></el-icon></span>
            <div>
              <strong>{{ t('演示支付') }}</strong>
              <p>{{ t('确认后生成模拟出票记录，无需提供银行卡信息。') }}</p>
            </div>
            <el-icon class="method-check" aria-hidden="true"><CircleCheckFilled /></el-icon>
          </div>
          <div class="time-notice" :class="{ expired: countdown <= 0 }">
            <span>{{ t(countdown > 0 ? '支付剩余时间' : '支付时限已过') }}</span>
            <strong>{{ formatCountdown(countdown) }}</strong>
          </div>
          <p v-if="paymentError" class="payment-error" role="alert">{{ t(paymentError) }}</p>
          <div class="payment-actions">
            <el-button class="pay-now" type="primary" @click="handlePay"
              :loading="paying" :disabled="busy || countdown <= 0">{{ t('模拟支付并出票') }}</el-button>
            <el-button @click="handleCancel" :loading="cancelling" :disabled="busy || countdown <= 0">{{ t('取消订单') }}</el-button>
          </div>
          <p class="payment-note"><el-icon aria-hidden="true"><Lock /></el-icon> {{ t('本次操作仅用于演示，不会产生扣款。') }}</p>
        </section>

        <aside class="payment-panel" :aria-label="t('订单摘要')">
          <h2>{{ t('订单摘要') }}</h2>
          <p class="order-number">{{ place(order.airlineName) }} {{ order.flightNo }}</p>
          <div class="summary-route">
            <strong>{{ place(order.departure) }}</strong><span aria-hidden="true">→</span><strong>{{ place(order.destination) }}</strong>
          </div>
          <dl class="order-information">
            <div><dt>{{ t('出发') }}</dt><dd>{{ displayTime(order.departureTime) }}</dd></div>
            <div><dt>{{ t('到达') }}</dt><dd>{{ displayTime(order.arrivalTime) }}</dd></div>
            <div><dt>{{ t('舱位') }}</dt><dd>{{ t(cabinName) }}</dd></div>
          </dl>
          <ul class="passenger-list" :aria-label="t('乘机人与座位')">
            <li v-for="passenger in passengers" :key="passenger.id">
              <span>{{ passenger.passengerName }}</span><strong>{{ passenger.seatNo || t('待分配') }}</strong>
            </li>
          </ul>
          <div class="payment-total"><span>{{ t('订单金额') }}</span><strong>¥{{ totalPrice }}</strong></div>
        </aside>
      </div>
    </main>
  </div>
</template>

<script setup>
import { t, place } from '@/i18n'
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, CircleCheckFilled, Lock, Tickets } from '@element-plus/icons-vue'
import BookingSteps from '@/components/BookingSteps.vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

const router = useRouter()
const route = useRoute()
const order = ref(null)
const passengers = ref([])
const loading = ref(true)
const loadError = ref('')
const canRetry = ref(false)
const paymentError = ref('')
const paying = ref(false)
const cancelling = ref(false)
const confirming = ref(false)
const busy = computed(() => paying.value || cancelling.value || confirming.value)
const countdown = ref(0)
let countdownTimer
const cabinNames = { economy: '经济舱', premium: '超级经济舱', business: '商务舱' }
const cabinName = computed(() => cabinNames[order.value?.cabin] || order.value?.cabin || '—')
const totalPrice = computed(() => passengers.value.reduce((sum, item) => sum + Number(item.price || 0), 0).toFixed(2))

onMounted(loadOrder)
onUnmounted(() => clearInterval(countdownTimer))

async function loadOrder() {
  clearInterval(countdownTimer)
  loading.value = true
  loadError.value = ''
  canRetry.value = false
  try {
    const detail = (await request.get(`/orders/${route.params.orderId}`)).data
    if (detail?.status === '已出票') {
      await showConfirmation(detail.id)
      return
    }
    if (detail?.status !== '待支付') {
      loadError.value = '该订单当前不可支付，请在我的行程中查看状态。'
      return
    }

    const list = (await request.get('/orders')).data
    const items = list.filter(item => item.orderNo === detail.orderNo && item.status === '待支付')
    order.value = detail
    passengers.value = items.length ? items : [detail]
    startCountdown(detail.createTime)
  } catch {
    loadError.value = '无法读取订单，请重试。'
    canRetry.value = true
  } finally {
    loading.value = false
  }
}

function showConfirmation(orderId) {
  return router.replace({ name: 'BookingConfirmation', params: { orderId } })
}

function startCountdown(created) {
  const localTime = created?.replace(' ', 'T')
  const stamp = localTime && Date.parse(/(?:Z|[+-]\d{2}:\d{2})$/.test(localTime) ? localTime : `${localTime}+08:00`)
  if (!Number.isFinite(stamp)) return
  const expiresAt = stamp + 5 * 60 * 1000
  const refresh = () => {
    countdown.value = Math.max(0, Math.ceil((expiresAt - Date.now()) / 1000))
    if (countdown.value <= 0) clearInterval(countdownTimer)
  }
  countdownTimer = setInterval(refresh, 1000)
  refresh()
}

function formatCountdown(seconds) {
  const mins = String(Math.floor(seconds / 60)).padStart(2, '0')
  const secs = String(seconds % 60).padStart(2, '0')
  return `${mins}:${secs}`
}

function displayTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}

async function handlePay() {
  if (busy.value || countdown.value <= 0) return
  paymentError.value = ''
  confirming.value = true
  try {
    await ElMessageBox.confirm(t('确认模拟支付并出票？本次操作不会扣款。'), t('模拟支付确认'), {
      confirmButtonText: t('确认支付'),
      cancelButtonText: t('取消'),
      type: 'info'
    })
    if (countdown.value <= 0) return

    paying.value = true
    const id = order.value.id
    try {
      await request.post(`/orders/${id}/pay`)
      ElMessage.success(t('模拟出票成功'))
      await showConfirmation(id)
    } catch {
      // 网络中断时先查状态，避免将已出票订单留在付款页。
      paymentError.value = '无法确认支付结果。请核对订单状态后再试。'
      await loadOrder()
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') paymentError.value = '暂时无法支付，请重试。'
  } finally {
    confirming.value = false
    paying.value = false
  }
}

async function handleCancel() {
  if (busy.value || countdown.value <= 0) return
  confirming.value = true
  paymentError.value = ''
  try {
    await ElMessageBox.confirm(t('确认取消此订单？取消后订单将无法恢复。'), t('取消确认'), {
      confirmButtonText: t('确认取消'),
      cancelButtonText: t('返回'),
      type: 'warning'
    })
    cancelling.value = true
    await request.post(`/orders/${order.value.id}/cancel`)
    ElMessage.success(t('订单已取消'))
    await router.push('/my-orders')
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') paymentError.value = '暂时无法取消订单，请重试。'
  } finally {
    confirming.value = false
    cancelling.value = false
  }
}
</script>

<style scoped>
.payment-page { max-width: 1110px; padding-top: clamp(16px, 3vw, 36px); padding-bottom: 80px; }
.back-action { display: inline-flex; align-items: center; gap: 4px; min-height: 44px; color: var(--av-text, #667085); }
.back-action:hover { color: var(--av-blue, #3867ff); }
.payment-header { margin: 6px 0 24px; }
.payment-header h1 { color: var(--av-ink, #111827); font-size: clamp(25px, 4vw, 36px); }
.payment-header p { margin-top: 7px; color: var(--av-text, #667085); }
.payment-layout { display: grid; grid-template-columns: minmax(0, 1fr) minmax(280px, .62fr); align-items: start; gap: 24px; }
.payment-panel {
  min-width: 0;
  padding: clamp(16px, 3vw, 28px);
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 20px);
  background: #fff;
}
.payment-panel h2 { margin-bottom: 16px; color: var(--av-ink, #111827); font-size: 20px; }
.payment-message { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px; }
.method {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  padding: 14px;
  border: 1px solid #cdd8fc;
  border-radius: 12px;
  background: #f6f8ff;
  color: var(--av-ink, #111827);
}
.method-icon { display: grid; place-items: center; width: 36px; height: 36px; color: #2c48b2; font-size: 20px; }
.method p, .payment-note { color: var(--av-text, #667085); font-size: 13px; line-height: 1.55; }
.method p { margin-top: 4px; }
.method-check { color: #2c48b2; font-size: 20px; }
.time-notice { display: flex; justify-content: space-between; align-items: center; margin-top: 16px; border-radius: 8px; padding: 10px 14px; background: #fff5e5; color: #825014; font-size: 14px; }
.time-notice strong { font-size: 20px; font-variant-numeric: tabular-nums; }
.time-notice.expired, .payment-error { color: #9b263c; }
.payment-error { margin-top: 12px; font-size: 14px; }
.payment-actions { display: flex; flex-wrap: wrap; gap: 12px; margin-top: 22px; }
.payment-actions :deep(.el-button) { min-height: 46px; margin-left: 0; }
.pay-now:not(:disabled) { background: var(--av-cta, #3867ff); border-color: transparent; }
.payment-note { display: flex; align-items: center; gap: 6px; margin-top: 16px; }
.payment-note .el-icon { flex: none; }
.order-number { color: var(--av-text, #667085); font-size: 14px; }
.summary-route { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; margin: 8px 0 16px; color: var(--av-ink, #111827); font-size: 23px; }
.summary-route span { color: var(--av-blue, #3867ff); }
.order-information > div, .passenger-list li, .payment-total { display: flex; justify-content: space-between; gap: 12px; align-items: baseline; padding: 5px 0; }
.order-information { color: var(--av-text, #667085); font-size: 14px; }
.order-information dd { text-align: right; color: var(--av-ink, #111827); }
.passenger-list { list-style: none; margin-top: 12px; padding-top: 10px; border-top: 1px solid var(--av-border, #e6eaf2); }
.passenger-list strong { color: #2c48b2; }
.payment-total { margin-top: 12px; padding-top: 14px; border-top: 1px solid var(--av-border, #e6eaf2); font-weight: 600; }
.payment-total strong { font-variant-numeric: tabular-nums; font-size: clamp(22px, 4vw, 29px); color: #2c48b2; }

@media (max-width: 740px) {
  .payment-layout { grid-template-columns: minmax(0, 1fr); gap: 14px; }
  .payment-layout aside { grid-row: 1; }
  .payment-page { padding-inline: 16px; }
}
@media (max-width: 430px) {
  .payment-actions { flex-direction: column; }
}
</style>
