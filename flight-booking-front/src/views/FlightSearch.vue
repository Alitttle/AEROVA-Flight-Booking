<template>
  <NavBar />
  <main class="page-container search-page">
    <section v-if="lastSearch" class="route-summary" :aria-label="t('当前查询')">
      <div>
        <h1 v-if="lastSearch.destination">{{ place(lastSearch.departure) }} <span aria-hidden="true">→</span> {{ place(lastSearch.destination) }}</h1>
        <h1 v-else>{{ t('航班 {number}', { number: lastSearch.flightNo }) }}</h1>
        <p><time :datetime="lastSearch.date">{{ flightDate(lastSearch.date, locale) }}</time> · {{ t(legs.length > 1 ? '分段搜索' : '单程') }}<template v-if="guestCount"> · {{ travelerCount(guestCount, t) }}</template><template v-if="cabin"> · {{ t(cabinNames[cabin]) }}</template></p>
      </div>
      <button v-if="!editingSearch" type="button" class="quiet-button" @click="editingSearch = true">{{ t('修改搜索') }}</button>
    </section>
    <h1 v-else class="page-title">{{ t('航班查询') }}</h1>

    <el-card v-show="editingSearch" class="search-panel" shadow="never">
      <el-tabs v-model="searchMode">
        <el-tab-pane :label="t('按航线查询')" name="city" />
        <el-tab-pane :label="t('按航班号查询')" name="flightNo" />
      </el-tabs>
      <FlightQueryForm :key="searchMode" ref="queryForm" v-model="form" :mode="searchMode"
        :loading="loading" @search="handleSearch">
        <template #actions><el-button :disabled="loading" @click="handleReset">{{ t('重置') }}</el-button></template>
      </FlightQueryForm>
    </el-card>

    <section v-if="legs.length > 1" class="segment-strip" :aria-label="t('行程分段')">
      <div class="segment-options">
        <button v-for="(leg, index) in legs" :key="index" type="button" class="quiet-button"
          :aria-pressed="activeLeg === index" :disabled="loading" @click="selectLeg(index)">
          {{ place(leg.departure) }} → {{ place(leg.destination) }} <time :datetime="leg.date">{{ flightDate(leg.date, locale, true) }}</time>
        </button>
      </div>
      <p>{{ t('每段航程单独预订并生成订单。') }}</p>
    </section>

    <div class="result-layout" :class="{ 'has-filters': searched && flights.length }">
      <component v-if="searched && flights.length" :is="isMobile ? ElDrawer : 'aside'"
        v-bind="isMobile ? drawerOptions : { 'aria-label': t('筛选航班') }"
        @update:model-value="filterDrawer = $event">
        <div class="filter-panel">
          <div v-if="!isMobile" class="filter-heading">
            <h2>{{ t('筛选航班') }}</h2>
            <button type="button" class="text-button" @click="clearFilters">{{ t('清除') }}</button>
          </div>
          <el-form label-position="top" class="filter-form">
            <el-form-item :label="t('价格区间')">
              <el-select v-model="filters.priceRange" :placeholder="t('全部')" clearable>
                <el-option :label="t('¥500 以下')" value="0-499" />
                <el-option :label="t('¥500 到 ¥999')" value="500-999" />
                <el-option :label="t('¥1,000 到 ¥1,999')" value="1000-1999" />
                <el-option :label="t('¥2,000 及以上')" value="2000-" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('起飞时段')">
              <el-select v-model="filters.timeRange" :placeholder="t('全部')" clearable>
                <el-option v-for="slot in timeSlots" :key="slot.value" :label="t(slot.label)" :value="slot.value" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('到达时段')">
              <el-select v-model="filters.arrivalRange" :placeholder="t('全部')" clearable>
                <el-option v-for="slot in timeSlots" :key="slot.value" :label="t(slot.label)" :value="slot.value" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('直飞 / 中转')">
              <el-select v-model="filters.isDirect" :placeholder="t('全部')" clearable>
                <el-option :label="t('直飞')" value="direct" /><el-option :label="t('中转')" value="transit" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('航空公司')">
              <el-select v-model="filters.airline" :placeholder="t('全部')" clearable>
                <el-option v-for="name in airlines" :key="name" :label="place(name)" :value="name" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('飞行时长')">
              <el-select v-model="filters.duration" :placeholder="t('全部')" clearable>
                <el-option :label="t('2 小时以内')" value="120" />
                <el-option :label="t('4 小时以内')" value="240" />
                <el-option :label="t('8 小时以内')" value="480" />
              </el-select>
            </el-form-item>
            <el-form-item :label="t('行李额')">
              <el-select v-model="filters.baggage" :placeholder="t('全部')" clearable>
                <el-option v-for="item in baggageOptions" :key="item" :label="baggageAllowance(item, t)" :value="item" />
              </el-select>
            </el-form-item>
          </el-form>
          <div v-if="isMobile" class="drawer-actions">
            <button type="button" class="quiet-button" @click="clearFilters">{{ t('清除筛选') }}</button>
            <button type="button" class="select-action" @click="filterDrawer = false">{{ t(displayedFlights.length === 1 ? '查看 1 个航班' : '查看 {count} 个航班', { count: displayedFlights.length }) }}</button>
          </div>
        </div>
      </component>

      <section class="results-main" :aria-labelledby="lastSearch ? 'result-title' : undefined">
        <template v-if="lastSearch">
          <div class="result-heading">
            <h2 id="result-title">{{ lastSearch.destination ? t('飞往{city}的航班', { city: place(lastSearch.destination) }) : t('航班查询结果') }}</h2>
            <p v-if="searched" role="status">{{ t(displayedFlights.length === 1 ? '共找到 1 个航班' : '共找到 {count} 个航班', { count: displayedFlights.length }) }}</p>
          </div>
          <div class="date-strip" :aria-label="t('查询日期')">
            <button v-for="day in dayOptions" :key="day.value" type="button" class="date-option"
              :aria-pressed="day.value === lastSearch.date" :disabled="loading" @click="changeDate(day.value)">
              <span>{{ day.label }}</span><time :datetime="day.value">{{ day.shortDate }}</time>
              <small v-if="day.value === lastSearch.date && lowestPrice !== null">{{ t('¥{amount} 起', { amount: lowestPrice }) }}</small>
            </button>
          </div>
        </template>

        <div v-if="searched && flights.length" class="results-tools">
          <div class="sort-controls" :aria-label="t('航班排序')">
            <button v-for="option in sortOptions" :key="option.value" type="button"
              :aria-pressed="sortOrder === option.value" @click="sortOrder = option.value">{{ t(option.label) }}</button>
          </div>
          <button v-if="isMobile" type="button" class="quiet-button" @click="filterDrawer = true">
            {{ t('筛选') }}<span v-if="activeFilters"> · {{ activeFilters }}</span>
          </button>
        </div>

        <div v-if="searched && displayedFlights.length" class="card-list">
          <article v-for="flight in displayedFlights" :key="flight.id" class="flight-card"
            :class="{ recommended: flights[0]?.id === flight.id }" @click="goDetail(flight)">
            <div class="flight-info">
              <div class="flight-airline">
                <span class="airline-icon" aria-hidden="true"><el-icon><Promotion /></el-icon></span>
                <div>
                  <p class="airline-name">{{ flight.airlineName ? place(flight.airlineName) : t('航空公司待确认') }}</p>
                  <p class="flight-no">{{ flight.flightNo }}</p>
                </div>
              </div>

              <div class="flight-route">
                <div class="route-endpoint">
                  <time>{{ toTime(flight.departureTime) }}</time><span>{{ place(flight.departure) }}</span>
                </div>
                <div class="route-track">
                  <span>{{ flightDuration(flight.duration, t) }}</span><span class="track-line" aria-hidden="true"></span>
                  <span>{{ t(isDirect(flight) ? '直飞' : '中转') }}</span>
                </div>
                <div class="route-endpoint">
                  <time>{{ toTime(flight.arrivalTime) }}</time><span>{{ place(flight.destination) }}</span>
                </div>
              </div>

              <div class="flight-fare">
                <p class="flight-price"><strong>{{ t('¥{amount} 起', { amount: flight.price }) }}</strong></p>
                <p class="flight-seats">{{ t(flight.seatsAvailable === 0 ? '已售罄' : flight.seatsAvailable === 1 ? '剩余 1 座' : '剩余 {count} 座', { count: flight.seatsAvailable }) }}</p>
              </div>
            </div>

            <div class="flight-footer">
              <div class="flight-meta">
                <span v-if="flights[0]?.id === flight.id" class="recommendation-label">{{ t('推荐') }}</span>
                <span v-if="flight.baggageAllowance">{{ t('行李额') }} · {{ baggageAllowance(flight.baggageAllowance, t) }}</span>
                <span v-if="flight.status">{{ t(flight.status === '取消' ? '已取消' : flight.status) }}</span>
              </div>
              <div class="flight-actions">
                <button type="button" class="quiet-button" @click.stop="goDetail(flight)">{{ t('详情') }}</button>
                <button type="button" class="select-action" :disabled="flight.seatsAvailable === 0"
                  @click.stop="goBook(flight)">{{ t(flight.seatsAvailable === 0 ? '已售罄' : '预订') }}</button>
              </div>
            </div>
            <details class="flight-extra" @click.stop>
              <summary>{{ t('展开详情') }}</summary>
              <p v-if="flight.aircraft">{{ t('机型 {aircraft}', { aircraft: place(flight.aircraft) }) }}</p>
              <p v-if="flight.onTimeRate != null">{{ t('历史准点率 {rate}%', { rate: flight.onTimeRate }) }}</p>
              <p v-if="flight.departureWeather || flight.destinationWeather">{{ t('天气 {departure} / {arrival}', { departure: flightWeather(flight.departureWeather, t), arrival: flightWeather(flight.destinationWeather, t) }) }}</p>
              <p v-if="!flight.aircraft && flight.onTimeRate == null && !flight.departureWeather && !flight.destinationWeather">{{ t('暂无更多航班信息。') }}</p>
            </details>
          </article>
        </div>

        <p v-if="loading" class="results-state" role="status">{{ t('正在查询航班…') }}</p>
        <div v-else-if="searchFailed" class="results-state">
          <p role="alert">{{ t('暂时无法查询航班，请重试。') }}</p>
          <button type="button" class="quiet-button" @click="handleSearch(lastSearch)">{{ t('重试') }}</button>
        </div>
        <div v-else-if="searched && !displayedFlights.length" class="results-state" aria-live="polite">
          <p>{{ t('未找到符合条件的航班') }}</p>
          <button v-if="flights.length" type="button" class="quiet-button" @click="clearFilters">{{ t('清除筛选') }}</button>
          <button v-else type="button" class="quiet-button" @click="focusDate">{{ t('换日期') }}</button>
        </div>
      </section>
    </div>
  </main>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { t, locale, place } from '@/i18n'
import { flightDate, flightDuration, flightWeather, baggageAllowance, travelerCount } from '@/locales/search'
import { ElDrawer } from 'element-plus'
import { Promotion } from '@element-plus/icons-vue'
import FlightQueryForm from '@/components/FlightQueryForm.vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

const router = useRouter()
const route = useRoute()
const savedSearch = readSavedSearch(route.query.search)
const queryForm = ref(null)
const cabinNames = { economy: '经济舱', premium: '高级经济舱', business: '商务舱' }
const cabin = Object.hasOwn(cabinNames, savedSearch.cabin) ? savedSearch.cabin : ''
const travellers = savedSearch.travellers && typeof savedSearch.travellers === 'object' ? savedSearch.travellers : null
const guestCount = ['adults', 'children', 'infants'].reduce((sum, key) => sum + (Number(travellers?.[key]) || 0), 0)
const legs = ref(Array.isArray(savedSearch.legs) ? savedSearch.legs.filter(leg =>
  leg && ['departure', 'destination', 'date'].every(key => typeof leg[key] === 'string')) : [])
const activeLeg = ref(Number.isInteger(savedSearch.activeLeg) && legs.value[savedSearch.activeLeg] ? savedSearch.activeLeg : 0)
const initialLeg = legs.value[activeLeg.value] || savedSearch
const form = ref({
  departure: initialLeg.departure || '',
  destination: initialLeg.destination || '',
  flightNo: savedSearch.flightNo || '',
  date: initialLeg.date || ''
})
const searchMode = ref(savedSearch.flightNo ? 'flightNo' : 'city')
const lastSearch = ref(null)
const editingSearch = ref(true)
const loading = ref(false)
const searched = ref(false)
const searchFailed = ref(false)
const flights = ref([])
const filterDrawer = ref(false)
const mobileQuery = window.matchMedia('(max-width: 760px)')
const isMobile = ref(mobileQuery.matches)
const drawerOptions = computed(() => ({
  modelValue: filterDrawer.value, title: t('筛选航班'), direction: 'btt', size: 'min(82dvh, 600px)', appendToBody: true
}))

const sortOptions = [
  { value: 'recommended', label: '推荐' },
  { value: 'price', label: '最低价' },
  { value: 'duration', label: '最短时长' }
]
const sortOrder = ref(sortOptions.some(option => option.value === savedSearch.sort) ? savedSearch.sort : 'recommended')
const timeSlots = [
  { label: '上午 06:00–12:00', value: 'morning' },
  { label: '下午 12:00–18:00', value: 'afternoon' },
  { label: '夜间 18:00–次日 06:00', value: 'night' }
]
const filters = reactive({ airline: '', timeRange: '', arrivalRange: '', priceRange: '', isDirect: '', duration: '', baggage: '' })
for (const key of Object.keys(filters)) {
  if (typeof savedSearch.filters?.[key] === 'string') filters[key] = savedSearch.filters[key]
}

const airlines = computed(() => [...new Set(flights.value.map(flight => flight.airlineName).filter(Boolean))])
const baggageOptions = computed(() => [...new Set(flights.value.map(flight => flight.baggageAllowance).filter(Boolean))])
const activeFilters = computed(() => Object.values(filters).filter(Boolean).length)
const lowestPrice = computed(() => {
  const prices = flights.value.filter(flight => flight.seatsAvailable > 0 && typeof flight.price === 'number').map(flight => flight.price)
  return prices.length ? Math.min(...prices) : null
})
const dayOptions = computed(() => {
  if (!lastSearch.value) return []
  const day = new Date(`${lastSearch.value.date}T12:00:00`)
  const today = new Date()
  today.setHours(12, 0, 0, 0)
  if (Number.isNaN(day.getTime())) return []
  day.setDate(day.getDate() - 1)
  const first = day < today ? today : day
  const weekday = new Intl.DateTimeFormat(locale.value, { weekday: 'short' })
  return [0, 1, 2].map(offset => {
    const date = new Date(first)
    date.setDate(first.getDate() + offset)
    const value = [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
    return { value, label: weekday.format(date), shortDate: flightDate(value, locale.value, true) }
  })
})

const displayedFlights = computed(() => {
  const [minPrice, maxPrice] = filters.priceRange.split('-')
  const matching = flights.value.filter(flight =>
    (!filters.airline || flight.airlineName === filters.airline)
    && (!filters.timeRange || inTimeSlot(flight.departureTime, filters.timeRange))
    && (!filters.arrivalRange || inTimeSlot(flight.arrivalTime, filters.arrivalRange))
    && (!filters.priceRange || (flight.price >= Number(minPrice) && (!maxPrice || flight.price <= Number(maxPrice))))
    && (!filters.isDirect || isDirect(flight) === (filters.isDirect === 'direct'))
    && (!filters.duration || flight.duration <= Number(filters.duration))
    && (!filters.baggage || flight.baggageAllowance === filters.baggage)
  )
  const field = sortOrder.value
  return field === 'recommended' ? matching : matching.sort((a, b) => a[field] - b[field])
})

onMounted(() => {
  mobileQuery.addEventListener('change', updateMobile)
  if (initialLeg.date) queryForm.value?.submit()
})
onUnmounted(() => mobileQuery.removeEventListener('change', updateMobile))

function updateMobile(event) {
  isMobile.value = event.matches
  if (!isMobile.value) filterDrawer.value = false
}

function readSavedSearch(value) {
  try {
    const saved = typeof value === 'string' ? JSON.parse(value) : null
    return saved && typeof saved === 'object' && !Array.isArray(saved) ? saved : {}
  } catch { return {} }
}

async function handleSearch(params) {
  if (loading.value || !params) return
  lastSearch.value = { ...params }
  if (legs.value.length) {
    if (params.flightNo) {
      legs.value = []
      activeLeg.value = 0
    } else {
      legs.value[activeLeg.value] = { ...params }
    }
  }
  editingSearch.value = false
  loading.value = true
  searched.value = false
  searchFailed.value = false
  flights.value = []
  try {
    const res = await request.post('/flights/query', params)
    flights.value = res.data.flights || []
    searched.value = true
  } catch { searchFailed.value = true }
  finally { loading.value = false }
}

function changeDate(date) {
  if (date === lastSearch.value?.date || loading.value) return
  form.value = { departure: '', destination: '', flightNo: '', ...lastSearch.value, date }
  searchMode.value = lastSearch.value.flightNo ? 'flightNo' : 'city'
  handleSearch({ ...lastSearch.value, date })
}

function selectLeg(index) {
  if (loading.value || activeLeg.value === index) return
  activeLeg.value = index
  const leg = legs.value[index]
  form.value = { flightNo: '', ...leg }
  searchMode.value = 'city'
  clearFilters()
  handleSearch(leg)
}

async function focusDate() {
  editingSearch.value = true
  await nextTick()
  queryForm.value?.focusDate()
}

function handleReset() {
  form.value = { departure: '', destination: '', flightNo: '', date: '' }
  queryForm.value?.clearValidation()
  lastSearch.value = null
  flights.value = []
  searched.value = false
  searchFailed.value = false
  sortOrder.value = 'recommended'
  legs.value = []
  activeLeg.value = 0
  clearFilters()
}

function clearFilters() {
  for (const key of Object.keys(filters)) filters[key] = ''
}

function toTime(value) { return value?.slice(11, 16) || '—' }
function isDirect(flight) { return flight.isDirect === 1 || flight.isDirect === true }

function inTimeSlot(value, slot) {
  const hour = Number(toTime(value).slice(0, 2))
  if (!Number.isFinite(hour)) return false
  if (slot === 'morning') return hour >= 6 && hour < 12
  if (slot === 'afternoon') return hour >= 12 && hour < 18
  return hour >= 18 || hour < 6
}

function goDetail(flight) {
  router.push({ name: 'FlightDetail', params: { id: flight.id }, query: searchContext() })
}

function goBook(flight) {
  router.push({ name: 'Booking', params: { flightId: flight.id }, query: searchContext() })
}

function searchContext() {
  if (!lastSearch.value) return {}
  const context = { ...lastSearch.value, filters, sort: sortOrder.value }
  if (legs.value.length) Object.assign(context, { legs: legs.value, activeLeg: activeLeg.value })
  if (cabin) context.cabin = cabin
  if (travellers) context.travellers = travellers
  return {
    search: JSON.stringify(context),
    ...(cabin ? { cabin } : {}),
    ...(travellers ? { travellers: JSON.stringify(travellers) } : {})
  }
}
</script>

<style scoped>
.search-page { max-width: 1280px; padding: 32px 24px 88px; }
.page-title, .route-summary h1 { color: var(--av-ink); font-size: clamp(26px, 4vw, 38px); line-height: 1.2; letter-spacing: -0.035em; }
.route-summary {
  display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 14px;
  padding: 22px 26px; margin-bottom: 20px; border-radius: var(--av-radius); background: #fff; border: 1px solid var(--av-border);
}
.route-summary h1 span { color: var(--av-blue); font-weight: 500; }
.route-summary p { color: var(--av-text); margin-top: 8px; font-size: 14px; font-variant-numeric: tabular-nums; }
.search-panel { margin-top: 12px; margin-bottom: 16px; border-color: var(--av-border); border-radius: var(--av-radius); }
.segment-strip { margin-bottom: 18px; }
.segment-options { display: flex; flex-wrap: wrap; gap: 8px; }
.segment-options :is(button[aria-pressed="true"], button:hover) { border-color: var(--av-blue); color: var(--av-blue); }
.segment-options time { font-variant-numeric: tabular-nums; }
.segment-strip p { margin-top: 8px; font-size: 13px; color: var(--av-text); }
.result-layout { display: grid; gap: 22px; }
.result-layout.has-filters { grid-template-columns: 240px minmax(0, 1fr); }
.result-layout > aside { align-self: start; position: sticky; top: 80px; }
.filter-panel {
  padding: 18px; border: 1px solid var(--av-border); border-radius: var(--av-radius);
  background: rgba(255, 255, 255, .82); backdrop-filter: blur(12px);
}
.filter-heading { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 12px; }
.filter-heading h2 { color: var(--av-ink); font-size: 17px; }
.filter-form :deep(.el-form-item) { margin-bottom: 12px; min-width: 0; }
.filter-form :deep(.el-form-item__label) { color: var(--av-ink); margin-bottom: 5px; }
.filter-form :deep(.el-select) { width: 100%; }
.result-heading { display: flex; justify-content: space-between; align-items: baseline; flex-wrap: wrap; gap: 10px; }
.result-heading h2 { color: var(--av-ink); font-size: clamp(20px, 3vw, 28px); letter-spacing: -0.025em; }
.result-heading p, .results-state { color: var(--av-text); font-size: 14px; }
.date-strip { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; margin-block: 14px; }
.date-option {
  display: flex; flex-wrap: wrap; align-items: baseline; justify-content: center; gap: 4px 8px;
  min-width: 0; min-height: 48px; padding: 8px; background: #fff; border: 1px solid var(--av-border);
  color: var(--av-text); border-radius: 12px; font: inherit; font-size: 14px; cursor: pointer;
}
.date-option[aria-pressed="true"] { color: var(--av-blue); border-color: var(--av-blue); background: #f5f7ff; }
.date-option time { color: var(--av-ink); font-variant-numeric: tabular-nums; font-weight: 650; }
.date-option small { font-size: 12px; }
.results-tools { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 16px; }
.sort-controls { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; padding: 3px; border: 1px solid var(--av-border); border-radius: 13px; background: #fff; }
.sort-controls button, .text-button { border: 0; background: transparent; font: inherit; cursor: pointer; color: var(--av-text); }
.sort-controls button { padding: 0 12px; min-height: 38px; border-radius: 9px; font-size: 14px; }
.sort-controls button[aria-pressed="true"] { color: var(--av-blue); background: #eef1ff; font-weight: 650; }
.text-button { color: var(--av-blue); }
.quiet-button, .select-action {
  min-height: 44px; padding: 0 14px; border-radius: 10px; border: 1px solid var(--av-border);
  background: #fff; color: var(--av-ink); font: inherit; font-size: 14px; font-weight: 600; cursor: pointer;
}
.select-action { min-width: 83px; border-color: transparent; background: var(--av-cta); color: #fff; }
.select-action:disabled, .date-option:disabled, .quiet-button:disabled { cursor: not-allowed; opacity: .62; }
.select-action:not(:disabled):hover, .quiet-button:not(:disabled):hover { filter: brightness(.95); }
.flight-card {
  padding: 18px 20px 14px; border: 1px solid var(--av-border); border-radius: var(--av-radius); background: #fff;
  box-shadow: var(--av-shadow); cursor: pointer;
}
.flight-card.recommended { border-color: transparent; background: linear-gradient(#fff, #fff) padding-box, var(--av-brand) border-box; }
.flight-card:hover { border-color: var(--av-blue); }
.flight-info { display: grid; grid-template-columns: minmax(130px, 1fr) minmax(0, 1.9fr) minmax(105px, auto); gap: 16px; align-items: center; }
.flight-airline { display: flex; align-items: center; gap: 10px; min-width: 0; }
.airline-icon { display: grid; place-items: center; width: 36px; height: 36px; border-radius: 10px; background: #f1f3fd; color: var(--av-blue); flex: 0 0 36px; }
.airline-name { font-size: 15px; color: var(--av-ink); font-weight: 650; }
.flight-no, .route-endpoint span, .route-track, .flight-seats, .flight-meta, .flight-extra { font-size: 13px; color: var(--av-text); line-height: 1.5; }
.flight-no { overflow-wrap: anywhere; }
.flight-route { display: grid; grid-template-columns: minmax(0, 1fr) minmax(65px, 1.15fr) minmax(0, 1fr); gap: 10px; align-items: center; }
.route-endpoint { display: grid; gap: 4px; }
.route-endpoint:last-child { text-align: right; }
.route-endpoint time { font-size: clamp(20px, 2.2vw, 29px); line-height: 1.1; color: var(--av-ink); font-weight: 650; font-variant-numeric: tabular-nums; }
.route-track { display: grid; gap: 4px; text-align: center; font-size: 12px; }
.track-line { height: 2px; background: var(--av-border); }
.flight-fare { text-align: right; }
.flight-price { color: var(--av-ink); font-variant-numeric: tabular-nums; white-space: nowrap; }
.flight-price strong { font-size: 32px; font-weight: 750; letter-spacing: -0.045em; margin-inline: 2px; }
.flight-price span { font-size: 13px; color: var(--av-text); }
.flight-footer { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 10px; margin-top: 14px; padding-top: 12px; border-top: 1px solid var(--av-border); }
.flight-meta, .flight-actions { display: flex; flex-wrap: wrap; gap: 8px 14px; align-items: center; }
.recommendation-label { color: var(--av-blue); font-weight: 650; }
.flight-extra { cursor: default; }
.flight-extra summary { color: var(--av-blue); min-height: 44px; line-height: 44px; cursor: pointer; width: fit-content; }
.results-state { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; margin-top: 10px; padding: 16px; border: 1px solid var(--av-border); border-radius: 12px; background: #fff; }
.drawer-actions { display: flex; justify-content: space-between; gap: 10px; margin-top: 12px; }

@media (min-width: 761px) and (max-width: 1040px) {
  .flight-info { grid-template-columns: minmax(0, 1fr) auto; }
  .flight-route { grid-row: 2; grid-column: 1 / -1; }
}
@media (max-width: 760px) {
  .search-page { padding: 18px 14px 88px; }
  .route-summary { padding: 16px; margin-bottom: 16px; }
  .result-layout.has-filters { grid-template-columns: minmax(0, 1fr); }
  .filter-panel { padding: 0; border: 0; background: transparent; backdrop-filter: none; }
  .filter-form { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 10px; }
  .filter-form :deep(.el-select__wrapper) { min-height: 44px; }
  .sort-controls button { min-height: 44px; padding-inline: 9px; font-size: 13px; }
  .flight-card { padding: 15px; }
  .flight-info { grid-template-columns: minmax(0, 1fr) auto; gap: 12px; }
  .flight-route { grid-row: 2; grid-column: 1 / -1; }
  .flight-price strong { font-size: 26px; }
  .flight-footer { align-items: start; }
}
</style>
