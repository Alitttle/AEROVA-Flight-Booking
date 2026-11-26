<template>
  <div>
    <div class="screen-only"><NavBar /></div>
    <main class="page-container confirmation-page">
      <div class="screen-only"><BookingSteps :current="5" /></div>

      <section v-if="loading" class="confirmation-message" role="status">{{ t('正在读取出票结果…') }}</section>
      <section v-else-if="error" class="confirmation-message">
        <h1>{{ t('出票确认') }}</h1>
        <p role="alert">{{ t(error) }}</p>
        <div class="message-actions">
          <el-button v-if="canRetry" @click="loadTicket">{{ t('重试') }}</el-button>
          <RouterLink class="secondary-action" to="/my-orders">{{ t('查看我的行程') }}</RouterLink>
        </div>
      </section>
      <template v-else-if="order">
        <header class="success-header">
          <div class="success-mark" aria-hidden="true"><el-icon><Check /></el-icon></div>
          <h1>{{ t('已完成模拟出票') }}</h1>
          <p>{{ t('行程已保存。下方凭证仅供演示。') }}</p>
        </header>

        <article class="ticket" :aria-label="t('模拟出票凭证')">
          <div class="ticket-main">
            <div class="ticket-heading">
              <div>
                <p class="ticket-brand">AEROVA</p>
                <h2>{{ t('模拟行程单') }}</h2>
              </div>
              <div class="ticket-flight">
                <span>{{ place(order.airlineName) }}</span><strong>{{ order.flightNo }}</strong>
              </div>
            </div>

            <div class="ticket-route">
              <div>
                <span>{{ t('出发') }}</span>
                <strong>{{ place(order.departure) }}</strong>
                <time :datetime="order.departureTime">{{ displayTime(order.departureTime) }}</time>
              </div>
              <div class="route-track" aria-hidden="true"><span>→</span></div>
              <div>
                <span>{{ t('到达') }}</span>
                <strong>{{ place(order.destination) }}</strong>
                <time :datetime="order.arrivalTime">{{ displayTime(order.arrivalTime) }}</time>
              </div>
            </div>

            <dl class="reference">
              <div><dt>{{ t('订单号') }}</dt><dd>{{ order.orderNo }}</dd></div>
              <div><dt>{{ t('舱位') }}</dt><dd>{{ t(cabinName) }}</dd></div>
            </dl>
          </div>

          <section class="ticket-travellers">
            <h3>{{ t('乘机人与座位') }}</h3>
            <ul>
              <li v-for="passenger in travellers" :key="passenger.id">
                <span>{{ passenger.passengerName }}</span>
                <strong>{{ passenger.seatNo || t('未分配') }}</strong>
              </li>
            </ul>
          </section>
        </article>

        <div class="confirmation-actions screen-only">
          <RouterLink class="primary-action" to="/my-orders">{{ t('查看我的行程') }}</RouterLink>
          <button class="secondary-action" type="button" @click="printTicket">
            <el-icon aria-hidden="true"><Printer /></el-icon> {{ t('打印或保存行程') }}
          </button>
          <button v-if="calendarReady" class="secondary-action" type="button" @click="downloadCalendar">
            <el-icon aria-hidden="true"><Calendar /></el-icon> {{ t('添加到日历') }}
          </button>
        </div>
      </template>
    </main>
  </div>
</template>

<script setup>
import { t, place, locale } from '@/i18n'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Calendar, Check, Printer } from '@element-plus/icons-vue'
import BookingSteps from '@/components/BookingSteps.vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

const route = useRoute()
const order = ref(null)
const travellers = ref([])
const loading = ref(true)
const error = ref('')
const canRetry = ref(false)
const cabinLabels = { economy: '经济舱', premium: '超级经济舱', business: '商务舱' }
const cabinName = computed(() => cabinLabels[order.value?.cabin] || order.value?.cabin || '—')
const calendarReady = computed(() => Boolean(utcStamp(order.value?.departureTime) && utcStamp(order.value?.arrivalTime)))
let loadVersion = 0

watch(() => route.params.orderId, loadTicket, { immediate: true })

async function loadTicket() {
  const version = ++loadVersion
  loading.value = true
  order.value = null
  travellers.value = []
  error.value = ''
  canRetry.value = false
  try {
    const detail = (await request.get(`/orders/${route.params.orderId}`)).data
    if (version !== loadVersion) return
    if (detail?.status !== '已出票') {
      error.value = '该订单当前没有可展示的出票凭证，请在我的行程中查看状态。'
      return
    }
    const list = (await request.get('/orders')).data
    if (version !== loadVersion) return
    const matching = list.filter(item => item.orderNo === detail.orderNo && item.status === '已出票')
    travellers.value = matching.length ? matching : [detail]
    order.value = detail
  } catch {
    if (version !== loadVersion) return
    error.value = '无法读取出票确认，请重试或回到我的行程。'
    canRetry.value = true
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

function displayTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}

function printTicket() {
  window.print()
}

function utcStamp(value) {
  if (!value) return ''
  const local = value.replace(' ', 'T')
  // 航班接口的本地时间统一使用 Asia/Shanghai。
  const date = new Date(/(?:Z|[+-]\d{2}:\d{2})$/.test(local) ? local : `${local}+08:00`)
  return Number.isFinite(date.getTime()) ? date.toISOString().replace(/[-:]/g, '').split('.')[0] + 'Z' : ''
}

function calendarText(value) {
  return String(value || '').replaceAll('\\', '\\\\').replaceAll(';', '\\;').replaceAll(',', '\\,')
    .replace(/\r?\n/g, '\\n')
}

function downloadCalendar() {
  const item = order.value
  if (!item || !calendarReady.value) return
  const name = t('{flight} {from} → {to}（演示）', { flight: item.flightNo, from: place(item.departure), to: place(item.destination) })
  const data = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    `PRODID:-//AEROVA//Demo Flight Booking//${locale.value === 'en' ? 'EN' : 'ZH'}`,
    'BEGIN:VEVENT',
    `UID:${item.id}@aerova.demo`,
    `DTSTAMP:${utcStamp(new Date().toISOString())}`,
    `DTSTART:${utcStamp(item.departureTime)}`,
    `DTEND:${utcStamp(item.arrivalTime)}`,
    `SUMMARY:${calendarText(name)}`,
    'END:VEVENT',
    'END:VCALENDAR',
    ''
  ].join('\r\n')
  const url = URL.createObjectURL(new Blob([data], { type: 'text/calendar;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = `aerova-${item.id}.ics`
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
</script>

<style scoped>
.confirmation-page { max-width: 920px; padding-top: clamp(16px, 3vw, 36px); padding-bottom: 80px; }
.confirmation-message {
  padding: 24px;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 20px);
  background: #fff;
  color: var(--av-ink, #111827);
}
.confirmation-message h1 { margin-bottom: 8px; font-size: 25px; }
.message-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; margin-top: 14px; }
.success-header {
  margin-bottom: 20px;
  padding: 26px 16px;
  border: 1px solid #dee6f4;
  border-radius: var(--av-radius, 20px);
  background: linear-gradient(124deg, #e5f8f2, #edf1ff 62%, #f0ebfc);
  color: var(--av-ink, #111827);
  text-align: center;
}
.success-mark {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  margin: 0 auto 12px;
  border-radius: 50%;
  background: #ccf2e5;
  color: #116651;
  font-size: 28px;
  animation: appear 220ms ease-out both;
}
@keyframes appear { from { transform: scale(.87); opacity: .55; } to { transform: scale(1); opacity: 1; } }
.success-header h1 { font-size: clamp(25px, 4vw, 36px); }
.success-header p { margin-top: 6px; color: var(--av-text, #667085); }
.ticket {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(190px, .38fr);
  overflow: hidden;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 20px);
  background: #fff;
}
.ticket-main, .ticket-travellers { padding: clamp(16px, 3.5vw, 28px); }
.ticket-heading { display: flex; justify-content: space-between; align-items: start; gap: 12px; }
.ticket-brand { color: #2c48b2; font-size: 14px; font-weight: 800; letter-spacing: .08em; }
.ticket-heading h2 { margin-top: 5px; color: var(--av-ink, #111827); font-size: 21px; }
.ticket-flight { display: grid; gap: 4px; text-align: right; color: var(--av-text, #667085); font-size: 13px; }
.ticket-flight strong { color: var(--av-ink, #111827); font-size: 18px; }
.ticket-route { display: grid; grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr); gap: 14px; align-items: center; margin: 22px 0; }
.ticket-route > div:not(.route-track) { display: grid; gap: 3px; }
.ticket-route > div:last-child { text-align: right; }
.ticket-route strong { font-size: clamp(19px, 3.5vw, 27px); color: var(--av-ink, #111827); }
.ticket-route time, .ticket-route span, .reference dt { color: var(--av-text, #667085); font-size: 13px; }
.route-track { display: grid; place-items: center; width: clamp(28px, 7vw, 74px); min-height: 30px; }
.route-track span { color: #2c48b2; font-size: 23px; }
.reference { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 12px; padding-top: 14px; border-top: 1px solid var(--av-border, #e6eaf2); }
.reference dd { margin-top: 4px; color: var(--av-ink, #111827); font-weight: 600; overflow-wrap: anywhere; }
.ticket-travellers { background: #f8f9fe; border-left: 1px dashed #c7d2e8; }
.ticket-travellers h3 { font-size: 16px; color: var(--av-ink, #111827); }
.ticket-travellers ul { margin-top: 12px; list-style: none; }
.ticket-travellers li { display: flex; justify-content: space-between; gap: 8px; padding: 8px 0; border-bottom: 1px solid var(--av-border, #e6eaf2); }
.ticket-travellers strong { color: #2c48b2; flex-shrink: 0; }
.confirmation-actions { display: flex; justify-content: center; flex-wrap: wrap; gap: 10px; margin-top: 20px; }
.primary-action, .secondary-action {
  display: inline-flex;
  justify-content: center;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  padding: 8px 16px;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: 10px;
  background: #fff;
  color: var(--av-ink, #111827);
  cursor: pointer;
  font: inherit;
}
.primary-action { background: var(--av-cta, #3867ff); border-color: transparent; color: #fff; font-weight: 600; }
.secondary-action:hover { border-color: var(--av-blue, #3867ff); color: #2c48b2; }

@media (max-width: 640px) {
  .confirmation-page { padding-inline: 16px; }
  .ticket { grid-template-columns: minmax(0, 1fr); }
  .ticket-travellers { border-left: 0; border-top: 1px dashed #c7d2e8; }
  .ticket-route { gap: 6px; }
  .confirmation-actions > * { flex: 1 1 145px; }
}
@media (prefers-reduced-motion: reduce) {
  .success-mark { animation: none; }
}
@media print {
  .screen-only, :global(.chat-widget) { display: none !important; }
  .confirmation-page { max-width: none; padding: 0; }
  .success-header, .ticket, .ticket-travellers { background: #fff; }
  .ticket { break-inside: avoid; }
}
</style>
