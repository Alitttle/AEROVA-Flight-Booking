<template>
  <NavBar />
  <main class="page-container detail-page">
    <button type="button" class="back-button" @click="goBack">
      <el-icon aria-hidden="true"><ArrowLeft /></el-icon> {{ t('返回航班列表') }}
    </button>

    <section v-if="loading" class="detail-state" aria-live="polite">{{ t('正在加载航班详情…') }}</section>
    <section v-else-if="!flight" class="detail-state">
      <p role="alert">{{ t('暂时无法加载航班详情，请重试。') }}</p>
      <button type="button" class="back-button" @click="loadFlight">{{ t('重试') }}</button>
    </section>
    <template v-else>
      <header class="detail-heading">
        <div>
          <h1>{{ place(flight.departure) }} <span aria-hidden="true">→</span> {{ place(flight.destination) }}</h1>
          <p>{{ place(flight.airlineName) }} · {{ flight.flightNo }} · {{ t(flight.isDirect ? '直飞' : '中转') }}</p>
        </div>
        <span v-if="flight.status" class="flight-status">{{ t(flight.status === '取消' ? '已取消' : flight.status) }}</span>
      </header>

      <div class="detail-layout">
        <div class="detail-content">
          <section class="detail-card" aria-labelledby="itinerary-title">
            <h2 id="itinerary-title">{{ t('航班行程') }}</h2>
            <ol class="itinerary">
              <li class="itinerary-stop">
                <div class="stop-time"><time>{{ timeOf(flight.departureTime) }}</time><span>{{ flightDate(flight.departureTime, locale) }}</span></div>
                <span class="stop-marker" aria-hidden="true"></span>
                <div class="stop-place"><h3>{{ place(flight.departure) }}</h3><p>{{ t('起飞') }}<template v-if="flight.departureWeather"> · {{ flightWeather(flight.departureWeather, t) }}</template></p></div>
              </li>
              <li class="itinerary-duration"><span></span><span class="duration-line" aria-hidden="true"></span><p><el-icon aria-hidden="true"><Clock /></el-icon> {{ flightDuration(flight.duration, t, '时长待确认') }}<template v-if="flight.aircraft"> · {{ place(flight.aircraft) }}</template></p></li>
              <li class="itinerary-stop">
                <div class="stop-time"><time>{{ timeOf(flight.arrivalTime) }}</time><span>{{ flightDate(flight.arrivalTime, locale) }}</span></div>
                <span class="stop-marker" aria-hidden="true"></span>
                <div class="stop-place"><h3>{{ place(flight.destination) }}</h3><p>{{ t('到达') }}<template v-if="flight.destinationWeather"> · {{ flightWeather(flight.destinationWeather, t) }}</template></p></div>
              </li>
            </ol>
          </section>

          <section class="detail-card policy-card" aria-labelledby="conditions-title">
            <h2 id="conditions-title">{{ t('行李与票规') }}</h2>
            <details open>
              <summary>{{ t('行李额') }}</summary>
              <p>{{ flight.baggageAllowance ? baggageAllowance(flight.baggageAllowance, t) : t('该航班暂未提供行李额信息。') }}</p>
            </details>
            <details>
              <summary>{{ t('退票与改签') }}</summary>
              <p>{{ t('已出票订单可申请退改签。距起飞超过 24 小时的退票手续费为票价的 10%，超过 2 小时且不超过 24 小时为 20%，2 小时以内为 30%。') }}</p>
              <p>{{ t('改签手续费为原票价的 5%。新票更贵时补差价，价格更低时差价不退。实际金额以订单报价为准。') }}</p>
            </details>
            <details>
              <summary>{{ t('舱位与机型') }}</summary>
              <p><template v-if="cabinName">{{ t('所选舱位 {cabin}。', { cabin: cabinName }) }} </template><template v-if="flight.aircraft">{{ t('执飞 {aircraft}。', { aircraft: place(flight.aircraft) }) }} </template>{{ t('可选舱位、余座与票价在预订页确认。') }}</p>
            </details>
            <details v-if="flight.onTimeRate != null">
              <summary>{{ t('历史准点率') }}</summary>
              <p>{{ flight.onTimeRate }}%</p>
            </details>
          </section>
        </div>

        <aside class="detail-card price-summary" aria-labelledby="price-title">
          <h2 id="price-title">{{ t('价格摘要') }}</h2>
          <dl>
            <div><dt>{{ t('单人基准票价') }}</dt><dd class="price-amount">¥{{ flight.price }}</dd></div>
            <div><dt>{{ t('航班余座') }}</dt><dd>{{ t('{count} 座', { count: flight.seatsAvailable }) }}</dd></div>
            <div v-if="cabinName"><dt>{{ t('所选舱位') }}</dt><dd>{{ cabinName }}</dd></div>
          </dl>
          <p>{{ t('此航班使用模拟支付。预订页会按舱位和乘机人显示应付金额。') }}</p>
          <button type="button" class="continue-button" :disabled="flight.seatsAvailable === 0" @click="goBook">
            {{ t(flight.seatsAvailable === 0 ? '已售罄' : '继续预订') }}
          </button>
        </aside>
      </div>
    </template>
  </main>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { t, locale, place } from '@/i18n'
import { flightDate, flightDuration, flightWeather, baggageAllowance } from '@/locales/search'
import { ArrowLeft, Clock } from '@element-plus/icons-vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

const route = useRoute()
const router = useRouter()
const flight = ref(null)
const loading = ref(true)
const cabinNames = { economy: '经济舱', premium: '高级经济舱', business: '商务舱' }
const cabinName = computed(() => Object.hasOwn(cabinNames, route.query.cabin) ? t(cabinNames[route.query.cabin]) : '')

watch(() => route.params.id, loadFlight, { immediate: true })

async function loadFlight() {
  const id = route.params.id
  if (!id) return
  loading.value = true
  flight.value = null
  try {
    const res = await request.get(`/flight/${id}`)
    if (route.params.id === id) flight.value = res.data
  } catch {
    // This page shows the retry action when no flight could be loaded.
  } finally {
    if (route.params.id === id) loading.value = false
  }
}

function timeOf(value) { return value?.slice(11, 16) || '—' }

function goBook() {
  router.push({ name: 'Booking', params: { flightId: flight.value.id }, query: route.query })
}

function goBack() {
  router.push({ name: 'FlightSearch', query: route.query.search ? { search: route.query.search } : {} })
}
</script>

<style scoped>
.detail-page { max-width: 1280px; padding: 22px 24px 90px; }
.back-button {
  display: inline-flex; align-items: center; gap: 6px; min-height: 44px; padding: 0 10px 0 0;
  border: 0; background: transparent; color: var(--av-blue); font: inherit; font-size: 14px; font-weight: 650; cursor: pointer;
}
.detail-heading { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 10px; margin: 14px 0 22px; }
.detail-heading h1 { color: var(--av-ink); font-size: clamp(28px, 4vw, 42px); letter-spacing: -0.035em; line-height: 1.2; }
.detail-heading h1 span { color: var(--av-blue); font-weight: 500; }
.detail-heading p { color: var(--av-text); margin-top: 7px; font-size: 15px; overflow-wrap: anywhere; }
.flight-status { color: var(--av-blue); border: 1px solid var(--av-border); background: #fff; border-radius: 999px; padding: 5px 10px; font-size: 13px; }
.detail-layout { display: grid; grid-template-columns: minmax(0, 1fr) minmax(260px, 330px); gap: 22px; align-items: start; }
.detail-content { display: grid; gap: 16px; min-width: 0; }
.detail-card, .detail-state {
  background: #fff; border: 1px solid var(--av-border); border-radius: var(--av-radius);
  box-shadow: var(--av-shadow); padding: 22px;
}
.detail-card h2 { color: var(--av-ink); font-size: 20px; margin-bottom: 18px; }
.itinerary { list-style: none; padding: 0; }
.itinerary-stop, .itinerary-duration { display: grid; grid-template-columns: 94px 14px minmax(0, 1fr); gap: 12px; align-items: center; }
.stop-time { display: grid; gap: 4px; font-variant-numeric: tabular-nums; }
.stop-time time { color: var(--av-ink); font-size: 25px; font-weight: 700; line-height: 1.15; }
.stop-time span, .stop-place p, .itinerary-duration p { color: var(--av-text); font-size: 13px; line-height: 1.55; }
.stop-place h3 { font-size: 19px; color: var(--av-ink); margin-bottom: 3px; }
.stop-marker { width: 12px; height: 12px; border: 2px solid var(--av-blue); border-radius: 50%; justify-self: center; }
.duration-line { width: 2px; height: 100%; min-height: 34px; background: var(--av-border); justify-self: center; }
.itinerary-duration p { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; }
.itinerary-duration .el-icon { color: var(--av-blue); }
.policy-card details { border-top: 1px solid var(--av-border); }
.policy-card summary { min-height: 44px; padding-block: 11px; color: var(--av-ink); font-weight: 650; cursor: pointer; }
.policy-card p { color: var(--av-text); font-size: 14px; line-height: 1.65; margin: 0 0 11px; }
.price-summary { position: sticky; top: 80px; }
.price-summary dl { margin: 0; }
.price-summary dl div { display: flex; justify-content: space-between; align-items: baseline; gap: 8px; margin-top: 9px; }
.price-summary dt, .price-summary dd { color: var(--av-text); font-size: 14px; }
.price-summary .price-amount { color: var(--av-ink); font-size: 32px; font-weight: 750; letter-spacing: -0.035em; font-variant-numeric: tabular-nums; }
.price-summary p { color: var(--av-text); font-size: 13px; line-height: 1.6; margin-top: 16px; padding-top: 12px; border-top: 1px solid var(--av-border); }
.continue-button {
  border: none; width: 100%; min-height: 48px; margin-top: 14px; border-radius: 12px;
  color: #fff; background: var(--av-cta); font: inherit; font-weight: 650; cursor: pointer;
}
.continue-button:disabled { opacity: .65; cursor: not-allowed; }
.continue-button:not(:disabled):hover { filter: brightness(.95); }
.detail-state { display: flex; flex-wrap: wrap; align-items: center; gap: 14px; color: var(--av-text); }

@media (max-width: 760px) {
  .detail-page { padding: 12px 14px 90px; }
  .detail-heading { margin-bottom: 15px; }
  .detail-layout { grid-template-columns: minmax(0, 1fr); gap: 14px; }
  .detail-card, .detail-state { padding: 16px; }
  .detail-card h2 { font-size: 18px; }
  .price-summary { position: static; }
  .itinerary-stop, .itinerary-duration { grid-template-columns: 77px 12px minmax(0, 1fr); gap: 9px; }
  .stop-time time { font-size: 22px; }
}
</style>
