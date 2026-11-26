<template>
  <NavBar />
  <main class="page-container trips">
    <header class="trips-header">
      <div>
        <h1>{{ t('我的行程') }}</h1>
        <p>{{ t('查看航班信息、继续预订或办理退改签。') }}</p>
      </div>
      <RouterLink to="/flights" class="trip-link">{{ t('查找航班') }} <ArrowRight aria-hidden="true" /></RouterLink>
    </header>

    <section class="trips-toolbar" :aria-label="t('查找行程')">
      <div class="trip-filters" role="group" :aria-label="t('行程状态')">
        <button v-for="group in groups" :key="group.id" type="button"
          :aria-pressed="selectedGroup === group.id" @click="selectedGroup = group.id">
          {{ t(group.label) }}
          <span v-if="!ordersLoading && !ordersError" aria-hidden="true">{{ groupCount(group.id) }}</span>
        </button>
      </div>
      <label class="trip-search">
        <Search aria-hidden="true" />
        <input v-model.trim="query" type="search" :aria-label="t('搜索行程')" :placeholder="t('订单号、航班号或城市')" />
      </label>
    </section>

    <el-skeleton v-if="ordersLoading" class="trip-state" :rows="3" />
    <section v-else-if="ordersError" class="trip-state">
      <h2>{{ t('暂时无法加载行程') }}</h2>
      <p>{{ t('请检查网络后重试。') }}</p>
      <el-button @click="fetchOrders">{{ t('重新加载') }}</el-button>
    </section>
    <section v-else-if="!visibleOrders.length" class="trip-state">
      <Ticket aria-hidden="true" class="empty-icon" />
      <h2>{{ t(query ? '没有找到匹配的行程' : emptyHeading) }}</h2>
      <p>{{ t(query ? '请核对订单号、航班号或城市。' : '已有预订会显示在这里。') }}</p>
      <el-button v-if="query" @click="query = ''">{{ t('清除搜索') }}</el-button>
      <RouterLink v-else-if="!orders.length" to="/flights" class="trip-link">{{ t('开始查票') }} <ArrowRight aria-hidden="true" /></RouterLink>
    </section>
    <section v-else class="trip-list" :aria-label="t('行程列表')">
      <article v-for="order in visibleOrders" :key="order.id" class="order-card">
        <div class="order-meta">
          <span class="order-number">{{ t('订单号') }} {{ order.orderNo }}</span>
          <span class="order-status" :data-tone="statusTone[displayStatus(order)] || 'neutral'">
            {{ t(displayStatus(order)) }}
          </span>
        </div>

        <div class="order-itinerary">
          <div class="order-route">
            <div>
              <h2>{{ place(order.departure) }}</h2>
              <p>{{ formatDate(order.departureTime) }}</p>
            </div>
            <div class="route-connection">
              <Promotion aria-hidden="true" />
              <span>{{ order.flightNo }}</span>
            </div>
            <div>
              <h2>{{ place(order.destination) }}</h2>
              <p>{{ formatDate(order.arrivalTime) }}</p>
            </div>
          </div>
          <div class="order-price">
            <span>{{ t('订单金额') }}</span>
            <strong>{{ order.price == null ? '—' : `¥${order.price.toLocaleString(locale)}` }}</strong>
          </div>
        </div>

        <div class="order-footer">
          <span>{{ place(order.airlineName) }}</span>
          <div v-if="pendingStatuses.has(displayStatus(order))" class="pending-actions">
            <span v-if="remainingSeconds(order) != null" class="order-countdown">{{ t('剩余 {time}', { time: formatCountdown(remainingSeconds(order)) }) }}</span>
            <RouterLink :to="order.status === '待选座' ? `/seat-select/${order.id}` : `/payment/${order.id}`" class="pending-link">
              {{ t(order.status === '待选座' ? '去选座位' : '去支付') }}
            </RouterLink>
          </div>
        </div>

        <details class="manage-booking">
          <summary>{{ t('管理预订') }} <ArrowDown aria-hidden="true" /></summary>
          <dl>
            <div><dt>{{ t('乘机人') }}</dt><dd>{{ order.passengerName || '—' }}</dd></div>
            <div><dt>{{ t('座位号') }}</dt><dd>{{ order.seatNo || t('未选座') }}</dd></div>
            <div><dt>{{ t('预订时间') }}</dt><dd>{{ formatDate(order.createTime) }}</dd></div>
          </dl>
          <div v-if="order.status === '已出票'" class="manage-actions">
            <RouterLink :to="`/booking-confirmation/${order.id}`">{{ t('查看出票凭证') }}</RouterLink>
            <RouterLink :to="changeRoute(order.id, 'refund')">{{ t('申请退票') }}</RouterLink>
            <RouterLink :to="changeRoute(order.id, 'change')">{{ t('申请改签') }}</RouterLink>
          </div>
        </details>
      </article>
    </section>
  </main>
</template>

<script setup>
import { t, place, locale } from '@/i18n'
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ArrowDown, ArrowRight, Promotion, Search, Ticket } from '@element-plus/icons-vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

const groups = [
  { id: 'all', label: '全部' },
  { id: 'upcoming', label: '即将出发' },
  { id: 'past', label: '历史行程' },
  { id: 'cancelled', label: '已取消' }
]
const pendingStatuses = new Set(['待选座', '待支付'])
const statusTone = {
  已出票: 'success', 已完成: 'neutral', 已改签: 'info', 待选座: 'info', 待支付: 'warning',
  已取消: 'danger', 已超时: 'danger'
}
const orders = ref([])
const ordersLoading = ref(true)
const ordersError = ref(false)
const selectedGroup = ref('all')
const query = ref('')
const now = ref(Date.now())
let ticker

const dateFormatter = computed(() => new Intl.DateTimeFormat(locale.value, {
  timeZone: 'Asia/Shanghai', year: 'numeric', month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23'
}))

// The API sends local flight times in Asia/Shanghai with no offset.
function timeMs(value) {
  if (!value) return NaN
  const iso = value.replace(' ', 'T')
  return Date.parse(/(?:[zZ]|[+-]\d{2}:\d{2})$/.test(iso) ? iso : `${iso}+08:00`)
}

function formatDate(value) {
  const timestamp = timeMs(value)
  return Number.isNaN(timestamp) ? '—' : dateFormatter.value.format(timestamp)
}

function remainingSeconds(order) {
  const created = timeMs(order.createTime)
  if (Number.isNaN(created)) return null
  return Math.max(0, Math.ceil((created + 5 * 60_000 - now.value) / 1000))
}

function displayStatus(order) {
  return pendingStatuses.has(order.status) && remainingSeconds(order) === 0 ? '已超时' : order.status
}

function orderGroup(order) {
  const status = displayStatus(order)
  if (status === '已取消' || status === '已超时' || status === '已退款') return 'cancelled'
  if (status === '已完成' || timeMs(order.departureTime) <= now.value) return 'past'
  return 'upcoming'
}

const filteredByQuery = computed(() => {
  const value = query.value.toLowerCase()
  if (!value) return orders.value
  return orders.value.filter(order => [order.orderNo, order.flightNo, order.departure, order.destination, place(order.departure), place(order.destination)]
    .some(field => String(field ?? '').toLowerCase().includes(value)))
})

function groupCount(id) {
  return id === 'all' ? filteredByQuery.value.length : filteredByQuery.value.filter(order => orderGroup(order) === id).length
}

const visibleOrders = computed(() => selectedGroup.value === 'all'
  ? filteredByQuery.value
  : filteredByQuery.value.filter(order => orderGroup(order) === selectedGroup.value))

const emptyHeading = computed(() => ({
  all: '暂无行程', upcoming: '暂无即将出发的行程', past: '暂无历史行程', cancelled: '暂无取消的预订'
})[selectedGroup.value])

async function fetchOrders() {
  ordersLoading.value = true
  ordersError.value = false
  try {
    const res = await request.get('/orders')
    orders.value = res.data || []
    now.value = Date.now()
  } catch {
    ordersError.value = true
  } finally {
    ordersLoading.value = false
  }
}

function formatCountdown(seconds) {
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
}

function changeRoute(orderId, type) {
  return { path: '/refund-change', query: { orderId, type } }
}

onMounted(() => {
  fetchOrders()
  ticker = setInterval(() => { now.value = Date.now() }, 1000)
})
onUnmounted(() => clearInterval(ticker))
</script>

<style scoped>
.trips { max-width: 1080px; padding-top: clamp(28px, 5vw, 60px); color: var(--av-ink, #111827); }
.trips-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 24px;
}
.trips-header h1 { font-size: clamp(28px, 4vw, 40px); line-height: 1.18; }
.trips-header p, .trip-state p { margin-top: 8px; color: var(--av-text, #505d74); }
.trip-link { display: inline-flex; align-items: center; gap: 5px; min-height: 44px; font-weight: 650; color: #2648b7; white-space: nowrap; }
.trip-link svg, .trip-search svg, .manage-booking summary svg { width: 17px; height: 17px; flex: none; }
.trips-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px;
  margin-bottom: 18px;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 22px);
  background: rgba(255, 255, 255, .8);
}
.trip-filters { display: flex; flex-wrap: wrap; gap: 4px; }
.trip-filters button {
  min-height: 44px;
  padding: 8px 12px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  font: inherit;
  font-size: 14px;
  color: var(--av-text, #505d74);
  cursor: pointer;
}
.trip-filters button[aria-pressed='true'] { color: #2648b7; background: #ebf0ff; font-weight: 650; }
.trip-filters button span { color: inherit; font-size: 12px; margin-left: 4px; }
.trip-search {
  display: flex;
  gap: 8px;
  align-items: center;
  flex: 0 1 260px;
  min-width: 0;
  padding: 0 11px;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: 10px;
  color: var(--av-text, #505d74);
  background: #fff;
}
.trip-search:focus-within { outline: 2px solid var(--av-blue, #3867ff); outline-offset: 2px; }
.trip-search input { width: 100%; min-width: 0; min-height: 44px; border: 0; outline: none; font: inherit; font-size: 14px; color: var(--av-ink, #111827); background: transparent; }
.trip-list { display: grid; gap: 14px; }
.order-card, .trip-state {
  padding: clamp(16px, 3vw, 26px);
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 22px);
  background: #fff;
}
.order-meta, .order-itinerary, .order-footer { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.order-number { color: var(--av-text, #505d74); font-size: 13px; overflow-wrap: anywhere; }
.order-status { flex: none; padding: 5px 9px; border-radius: 8px; font-size: 13px; font-weight: 650; background: #eff2f8; color: #3e4a61; }
.order-status[data-tone='success'] { background: #e4f8ef; color: #126346; }
.order-status[data-tone='warning'] { background: #fff3de; color: #805107; }
.order-status[data-tone='info'] { background: #ebf0ff; color: #2949a5; }
.order-status[data-tone='danger'] { background: #fff0f1; color: #8b2b43; }
.order-itinerary { margin: 20px 0 14px; }
.order-route { display: grid; grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr); align-items: center; gap: clamp(8px, 3vw, 28px); max-width: 600px; width: 100%; }
.order-route h2 { font-size: clamp(19px, 2.5vw, 27px); line-height: 1.2; overflow-wrap: anywhere; }
.order-route p { margin-top: 4px; font-size: 13px; color: var(--av-text, #505d74); }
.route-connection { display: grid; place-items: center; gap: 4px; font-size: 11px; color: var(--av-text, #505d74); }
.route-connection svg { width: 19px; height: 19px; color: var(--av-blue, #3867ff); }
.order-price { text-align: right; flex: none; }
.order-price span { display: block; font-size: 12px; color: var(--av-text, #505d74); }
.order-price strong { display: block; font-size: clamp(20px, 3vw, 30px); font-variant-numeric: tabular-nums; }
.order-footer { color: var(--av-text, #505d74); font-size: 14px; }
.pending-actions, .manage-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.order-countdown { color: #805107; font-variant-numeric: tabular-nums; }
.pending-link { display: inline-grid; align-items: center; min-height: 44px; border-radius: 10px; padding: 8px 12px; background: var(--av-cta, #3867ff); color: white; }
.manage-booking { margin-top: 14px; padding-top: 8px; border-top: 1px solid var(--av-border, #e6eaf2); }
.manage-booking summary { display: flex; align-items: center; gap: 6px; min-height: 44px; width: fit-content; cursor: pointer; font-size: 14px; font-weight: 650; color: #2648b7; }
.manage-booking summary::-webkit-details-marker { display: none; }
.manage-booking[open] summary svg { transform: rotate(180deg); }
.manage-booking dl { display: flex; flex-wrap: wrap; gap: 12px 24px; padding: 5px 0 10px; }
.manage-booking dt { font-size: 12px; color: var(--av-text, #505d74); }
.manage-booking dd { margin-top: 4px; font-size: 14px; overflow-wrap: anywhere; }
.manage-actions a { display: grid; align-items: center; min-height: 44px; color: #2648b7; font-size: 14px; }
.manage-actions a:hover, .trip-link:hover { text-decoration: underline; }
.trip-state { text-align: center; }
.trip-state h2 { font-size: 20px; }
.trip-state :is(button, a) { margin-top: 10px; }
.empty-icon { width: 29px; height: 29px; margin-bottom: 8px; color: var(--av-blue, #3867ff); }
.trips :is(button, a, summary):focus-visible { outline: 2px solid var(--av-blue, #3867ff); outline-offset: 2px; }

@media (max-width: 640px) {
  .trips-header { align-items: flex-start; margin-bottom: 18px; }
  .trips-header p { font-size: 14px; }
  .trips-toolbar { flex-direction: column; align-items: stretch; gap: 7px; }
  .trip-filters { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); }
  .trip-filters button { padding: 7px 3px; }
  .trip-filters button span { display: none; }
  .trip-search { flex-basis: auto; }
  .order-itinerary { display: grid; }
  .order-route > :last-child { text-align: right; }
  .order-price { text-align: left; }
  .order-footer { flex-wrap: wrap; }
}
</style>
