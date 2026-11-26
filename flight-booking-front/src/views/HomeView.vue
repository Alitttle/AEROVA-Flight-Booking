<template>
  <div class="home-view">
    <NavBar />
    <main class="page-container home-main">
      <section class="hero" aria-labelledby="home-title">
        <img class="hero-photo" src="/destination-shanghai.jpg" alt="" fetchpriority="high" />
        <div class="hero-copy">
          <h1 id="home-title">{{ t('下一站，去哪儿？') }}</h1>
          <p>{{ t('选好出发日期，比较航班时间和票价。') }}</p>
        </div>

        <section class="home-search av-glass" aria-labelledby="search-heading">
          <div class="search-heading">
            <h2 id="search-heading">{{ t('航班查询') }}</h2>
            <el-radio-group v-model="tripMode" class="trip-modes" :aria-label="t('行程类型')" @change="journeyError = ''">
              <el-radio-button value="one-way">{{ t('单程') }}</el-radio-button>
              <el-radio-button value="round-trip">{{ t('往返') }}</el-radio-button>
              <el-radio-button value="multi-city">{{ t('多城市') }}</el-radio-button>
            </el-radio-group>
          </div>
          <FlightQueryForm v-model="form" submit-label="查询航班" @search="openResults">
            <template #fields>
              <div v-if="tripMode === 'round-trip'" class="additional-segments">
                <label class="choice-label" for="return-date">{{ t('返程日期') }}</label>
                <el-date-picker id="return-date" v-model="returnDate" type="date" value-format="YYYY-MM-DD"
                  :placeholder="t('选择返程日期')" :disabled-date="date => beforeStart(date, form.date || tomorrow)" />
              </div>
              <div v-if="tripMode === 'multi-city'" class="additional-segments segments-list">
                <div v-for="(leg, index) in otherLegs" :key="index" class="segment">
                  <p class="segment-name">{{ t('第 {n} 段', { n: index + 2 }) }}<span v-if="originFor(index)" class="segment-origin">{{ t('从 {city} 出发', { city: place(originFor(index)) }) }}</span></p>
                  <div>
                    <label class="choice-label" :for="`leg-city-${index}`">{{ t('到达城市') }}</label>
                    <select :id="`leg-city-${index}`" v-model="leg.destination">
                      <option value="" disabled>{{ t('选择城市') }}</option>
                      <option v-for="city in flightCities" :key="city" :value="city" :disabled="city === originFor(index)">{{ place(city) }}</option>
                    </select>
                  </div>
                  <div>
                    <label class="choice-label" :for="`leg-date-${index}`">{{ t('出发日期') }}</label>
                    <el-date-picker :id="`leg-date-${index}`" v-model="leg.date" type="date" value-format="YYYY-MM-DD"
                      :placeholder="t('选择出发日期')" :disabled-date="date => beforeStart(date, otherLegs[index - 1]?.date || form.date || tomorrow)" />
                  </div>
                  <button v-if="index === otherLegs.length - 1 && otherLegs.length > 1" type="button" class="text-button" @click="otherLegs.pop()">{{ t('移除') }}</button>
                </div>
                <button v-if="otherLegs.length < 3" type="button" class="text-button" @click="otherLegs.push({ destination: '', date: '' })">{{ t('添加航段') }}</button>
              </div>
              <div class="journey-choice">
                <span id="traveller-label" class="choice-label">{{ t('乘机人数') }}</span>
                <el-popover placement="bottom-start" trigger="click" :width="278">
                  <template #reference>
                    <button type="button" class="traveller-trigger" aria-haspopup="dialog" aria-labelledby="traveller-label traveller-count">
                      <span id="traveller-count">{{ travelerCount(partySize, t) }}</span>
                      <el-icon aria-hidden="true"><ArrowDown /></el-icon>
                    </button>
                  </template>
                  <div class="traveller-controls" role="group" :aria-label="t('乘机人数')">
                    <div v-for="group in travellerGroups" :key="group.key" class="traveller-row">
                      <div><strong>{{ t(group.label) }}</strong><p>{{ t(group.age) }}</p></div>
                      <div class="counter">
                        <button type="button" :aria-label="t('减少{group}', { group: t(group.label) })" :disabled="!canRemove(group.key)" @click="travellers[group.key]--">−</button>
                        <span aria-live="polite">{{ travellers[group.key] }}</span>
                        <button type="button" :aria-label="t('增加{group}', { group: t(group.label) })" :disabled="!canAdd(group.key)" @click="travellers[group.key]++">+</button>
                      </div>
                    </div>
                  </div>
                </el-popover>
              </div>
              <div class="journey-choice">
                <label class="choice-label" for="cabin-choice">{{ t('舱位') }}</label>
                <select id="cabin-choice" v-model="cabin">
                  <option value="economy">{{ t('经济舱') }}</option>
                  <option value="premium">{{ t('超级经济舱') }}</option>
                  <option value="business">{{ t('商务舱') }}</option>
                </select>
              </div>
            </template>
          </FlightQueryForm>
          <p v-if="journeyError" class="form-error" role="alert">{{ t(journeyError, { n: invalidLeg }) }}</p>
          <p v-if="tripMode !== 'one-way'" class="segment-note">{{ t('可逐段比较航班，每段单独预订。') }}</p>
        </section>
      </section>

      <section v-if="demo" class="demo-route" aria-labelledby="demo-title">
        <div><h2 id="demo-title">{{ t('演示航线') }}</h2><time :datetime="demo.date">{{ t('{date} 出发', { date: flightDate(demo.date, locale) }) }}</time></div>
        <p class="route-name">{{ place(demo.departure) }} <span aria-hidden="true">→</span> {{ place(demo.destination) }}</p>
        <button type="button" class="text-button" @click="fillDemo">{{ t('填入演示航线') }}</button>
      </section>

      <section id="destinations" class="home-section" aria-labelledby="destination-title">
        <div class="section-heading"><h2 id="destination-title">{{ t('热门目的地') }}</h2><p>{{ t('从一段短途航班开始。') }}</p></div>
        <div class="destination-grid">
          <button v-for="destination in destinations" :key="destination.city" type="button" class="destination-card" @click="openDestination(destination)">
            <img :src="destination.image" :alt="t(destination.scene)" loading="lazy" />
            <div class="destination-label"><span><strong>{{ place(destination.city) }}</strong><small>{{ t(destination.scene) }}</small></span><span class="card-arrow" aria-hidden="true">↗</span></div>
          </button>
        </div>
      </section>

      <section id="featured" class="home-section" aria-labelledby="featured-title">
        <div class="section-heading"><h2 id="featured-title">{{ t('特选航班') }}</h2><p v-if="demo">{{ t('{date} · 演示票价为当前查询结果', { date: flightDate(demo.date, locale) }) }}</p></div>
        <div v-if="featured.length" class="featured-list">
          <RouterLink v-for="flight in featured" :key="flight.id" :to="{ name: 'FlightDetail', params: { id: flight.id } }" class="featured-row">
            <span><strong>{{ place(flight.departure) }} → {{ place(flight.destination) }}</strong><small>{{ flight.flightNo }} · {{ t('{time} 起飞', { time: flight.departureTime.slice(11,16) }) }}</small></span>
            <span class="featured-price">¥{{ flight.price.toLocaleString(locale) }} <span aria-hidden="true">↗</span></span>
          </RouterLink>
        </div>
        <p v-else class="featured-empty">{{ t('查询航线和日期，获取可预订的航班与票价。') }}</p>
      </section>

      <footer class="home-footer">
        <RouterLink to="/" class="footer-brand">AEROVA</RouterLink>
        <details class="credits">
          <summary>{{ t('摄影来源') }}</summary>
          <p><a href="https://commons.wikimedia.org/wiki/File:Shanghai,_China_skyline.jpg" target="_blank" rel="noopener">{{ place('上海') }} · Quintin Soloviev</a> · <a href="https://creativecommons.org/licenses/by/4.0/" target="_blank" rel="noopener">{{ t('知识共享署名 4.0') }}</a></p>
          <p><a href="https://commons.wikimedia.org/wiki/File:Forbidden_City_Panorama_4.JPG" target="_blank" rel="noopener">{{ place('北京') }} · Tojan76</a> · <a href="https://creativecommons.org/licenses/by-sa/3.0/" target="_blank" rel="noopener">{{ t('知识共享署名—相同方式共享 3.0') }}</a></p>
          <p><a href="https://commons.wikimedia.org/wiki/File:West_Lake_Sunset.jpg" target="_blank" rel="noopener">{{ place('杭州') }} · Takashishin</a> · <a href="https://creativecommons.org/licenses/by/4.0/" target="_blank" rel="noopener">{{ t('知识共享署名 4.0') }}</a></p>
          <p>{{ t('图片以裁切适配版面。') }}</p>
        </details>
      </footer>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { t, locale, place } from '@/i18n'
import { flightDate, travelerCount } from '@/locales/search'
import { ArrowDown } from '@element-plus/icons-vue'
import FlightQueryForm from '@/components/FlightQueryForm.vue'
import NavBar from '@/components/NavBar.vue'
import { flightCities } from '@/utils/flightCities'
import request from '@/utils/request'

const router = useRouter()
const form = ref({ departure: '', destination: '', date: '' })
const demo = ref(null)
const featured = ref([])
const tripMode = ref('one-way')
const returnDate = ref('')
const otherLegs = ref([{ destination: '', date: '' }])
const cabin = ref('economy')
const travellers = reactive({ adults: 1, children: 0, infants: 0 })
const partySize = computed(() => travellers.adults + travellers.children + travellers.infants)
const journeyError = ref('')
const invalidLeg = ref(null)
const tomorrow = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit' })
  .format(Date.now() + 86_400_000)

const travellerGroups = [
  { key: 'adults', label: '成人', age: '12 岁及以上' },
  { key: 'children', label: '儿童', age: '2–11 岁' },
  { key: 'infants', label: '婴儿', age: '不足 2 岁' }
]
const destinations = [
  { city: '上海', origin: '北京', scene: '外滩与陆家嘴天际线', image: '/destination-shanghai.jpg' },
  { city: '北京', origin: '上海', scene: '从景山俯瞰紫禁城', image: '/destination-beijing.jpg' },
  { city: '杭州', origin: '北京', scene: '西湖晚霞', image: '/destination-hangzhou.jpg' }
]

onMounted(async () => {
  if (import.meta.env.VITE_DEMO_MODE !== 'true') return
  try {
    const { data } = await request.get('/flights/demo')
    demo.value = data
    if (!Object.values(form.value).some(Boolean)) fillDemo()
    const { data: matches } = await request.post('/flights/query', { date: data.date })
    const available = (matches?.flights || []).filter(flight => flight.flightNo.startsWith('DEMO') && flight.seatsAvailable > 0)
      .sort((a, b) => a.price - b.price)
    const routes = new Set()
    featured.value = available.filter(flight => {
      const key = `${flight.departure}→${flight.destination}`
      if (routes.has(key)) return false
      routes.add(key)
      return true
    }).slice(0, 3)
  } catch {
    // The search form also works without the demo shortcut.
  }
})

function canAdd(group) {
  return partySize.value < 5 && (group !== 'infants' || travellers.infants < travellers.adults)
}

function canRemove(group) {
  return group === 'adults' ? travellers.adults > Math.max(1, travellers.infants) : travellers[group] > 0
}

function fillDemo() {
  tripMode.value = 'one-way'
  journeyError.value = ''
  form.value = { ...demo.value }
}

function originFor(index) {
  return index === 0 ? form.value.destination : otherLegs.value[index - 1].destination
}

function beforeStart(date, start) {
  const [year, month, day] = start.split('-').map(Number)
  return date < new Date(year, month - 1, day)
}

function openDestination(place) {
  tripMode.value = 'one-way'
  form.value = { departure: place.origin, destination: place.city, date: demo.value?.date || tomorrow }
  openResults(form.value)
}

function openResults(params) {
  journeyError.value = ''
  const legs = [params]
  if (tripMode.value === 'round-trip') {
    if (!returnDate.value || returnDate.value < params.date) {
      journeyError.value = '请选择不早于去程的返程日期。'
      return
    }
    legs.push({ departure: params.destination, destination: params.departure, date: returnDate.value })
  }
  if (tripMode.value === 'multi-city') {
    for (const [index, leg] of otherLegs.value.entries()) {
      const previous = legs.at(-1)
      if (!leg.destination || leg.destination === previous.destination || !leg.date || leg.date < previous.date) {
        invalidLeg.value = index + 2
        journeyError.value = '请检查第 {n} 段的城市和日期，出发日期须不早于上一段。'
        return
      }
      legs.push({ departure: previous.destination, destination: leg.destination, date: leg.date })
    }
  }
  const search = { ...params, searchMode: 'city', cabin: cabin.value, travellers: { ...travellers } }
  if (legs.length > 1) Object.assign(search, { legs, activeLeg: 0 })
  router.push({ name: 'FlightSearch', query: { search: JSON.stringify(search) } })
}
</script>

<style scoped>
.home-main { padding-top: 18px; padding-bottom: 36px; }
.hero {
  position: relative;
  display: grid;
  isolation: isolate;
  overflow: hidden;
  padding: 53px clamp(20px, 5vw, 68px) 38px;
  border-radius: 32px;
  background: radial-gradient(ellipse at 7% 22%, #2b4bdb, transparent 64%), linear-gradient(122deg, #151144 14%, #2d236a 66%, #1b6495);
}
.hero-photo { position: absolute; z-index: -2; inset: 0 0 auto auto; width: 66%; height: 100%; object-fit: cover; object-position: right 45%; opacity: .87; }
.hero::after { content: ''; position: absolute; z-index: -1; inset: 0; background: linear-gradient(90deg, #201960 2%, #232068 32%, #27236980 61%, #304ebf08 100%); }
.hero-copy { margin: 0 0 34px; color: white; }
.hero-copy h1 { font-size: clamp(44px, 5.7vw, 76px); line-height: 1.2; letter-spacing: -.02em; font-weight: 750; }
.hero-copy p { margin-top: 20px; font-size: clamp(15px, 1.8vw, 19px); color: #edf1ff; }
.home-search { padding: 22px 26px 24px; background: rgba(248,250,255,.92); }
.search-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 16px; }
.search-heading h2 { font-size: 21px; letter-spacing: -.03em; }
.trip-modes :deep(.el-radio-button__inner) { border-radius: 8px; border: 0; min-height: 34px; }
.trip-modes :deep(.el-radio-button) { margin-left: 3px; }
.home-search :deep(.query-form) { grid-template-columns: repeat(3, minmax(0,1fr)); align-items: start; gap: 12px 16px; }
.home-search :deep(.query-actions) { align-self: end; padding-top: 0; width: 100%; }
.home-search :deep(.query-submit) { width: 100%; }
.journey-choice, .additional-segments > div { min-width: 0; }
.choice-label { display: block; font-size: 14px; color: #343d4b; line-height: 22px; margin-bottom: 8px; }
.journey-choice :is(select, button), .additional-segments select {
  width: 100%; min-width: 0; min-height: 44px; padding: 0 11px; font: inherit; font-size: 14px;
  color: var(--av-ink); background: #fff; border: 1px solid var(--el-border-color); border-radius: 5px;
}
.traveller-trigger { display: flex; align-items: center; justify-content: space-between; gap: 8px; cursor: pointer; }
.traveller-row { display: flex; align-items: center; justify-content: space-between; padding-block: 9px; gap: 8px; }
.traveller-row p { font-size: 12px; color: var(--av-text); margin-top: 2px; }
.counter { display: flex; align-items: center; gap: 10px; font-variant-numeric: tabular-nums; }
.counter button { width: 42px; height: 42px; border: 1px solid var(--av-border); border-radius: 9px; background: #eef1ff; color: #294ab6; font: inherit; font-size: 19px; cursor: pointer; }
.counter button:disabled { opacity: .5; cursor: default; }
.additional-segments { grid-column: 1 / -1; }
.additional-segments :deep(.el-date-editor) { width: 100%; max-width: 310px; }
.additional-segments :deep(.el-input__wrapper) { min-height: 44px; }
.segment { display: grid; grid-template-columns: 1fr 1fr 1fr auto; gap: 12px; align-items: end; margin-bottom: 12px; }
.segment-name { align-self: center; font-weight: 650; }
.segment-origin { display: block; margin-top: 3px; font-size: 13px; color: var(--av-text); }
.form-error, .segment-note { font-size: 14px; margin-top: 12px; }
.form-error { color: #a02241; }
.segment-note { color: var(--av-text); }
.text-button { min-height: 44px; border: 0; background: transparent; color: #2849bf; font: inherit; font-weight: 600; cursor: pointer; }
.text-button:hover { text-decoration: underline; text-underline-offset: 4px; }
.demo-route { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 16px 25px; margin-top: 16px; border: 1px solid #dfe5ff; border-radius: 16px; background: #eff2ff; }
.demo-route h2 { font-size: 15px; }
.demo-route time { display: block; font-size: 13px; margin-top: 4px; color: var(--av-text); }
.route-name { font-size: 19px; font-weight: 650; }
.route-name span { color: #3654c2; margin-inline: 6px; }
.home-section { margin-top: 48px; scroll-margin-top: 12px; }
.section-heading { margin-bottom: 16px; }
.section-heading h2 { font-size: clamp(22px, 3vw, 30px); letter-spacing: -.03em; }
.section-heading p { color: var(--av-text); margin-top: 5px; font-size: 14px; }
.destination-grid { display: grid; grid-template-columns: repeat(3, minmax(0,1fr)); gap: 18px; }
.destination-card { position: relative; isolation: isolate; overflow: hidden; display: flex; align-items: flex-end; min-height: 208px; padding: 20px; border: 0; border-radius: var(--av-radius); background: #2b3767; text-align: left; color: white; cursor: pointer; font: inherit; }
.destination-card img, .destination-card::after { position: absolute; inset: 0; width: 100%; height: 100%; }
.destination-card img { object-fit: cover; z-index: -2; transition: transform .25s ease; }
.destination-card::after { content: ''; z-index: -1; background: linear-gradient(0deg,#101733c9,#18204100 75%); }
.destination-card:hover img { transform: scale(1.035); }
.destination-label { display: flex; align-items: flex-end; justify-content: space-between; width: 100%; gap: 12px; }
.destination-label strong { font-size: 25px; }
.destination-label small, .featured-row small { display: block; margin-top: 5px; }
.card-arrow { display: grid; place-items: center; min-width: 38px; height: 38px; border-radius: 50%; background: #ffffff25; border: 1px solid #ffffff50; font-size: 19px; }
.featured-list { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 16px; }
.featured-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 19px; border: 1px solid var(--av-border); border-radius: 16px; background: white; }
.featured-row:hover { border-color: #98a9ff; }
.featured-row small, .featured-empty { color: var(--av-text); font-size: 13px; }
.featured-price { color: #274abe; font-size: 20px; font-weight: 750; white-space: nowrap; font-variant-numeric: tabular-nums; }
.home-footer { display: flex; justify-content: space-between; align-items: start; gap: 18px; margin-top: 52px; padding-top: 22px; border-top: 1px solid var(--av-border); }
.footer-brand { letter-spacing: .14em; font-weight: 750; }
.credits { max-width: 100%; color: var(--av-text); font-size: 13px; }
.credits summary { cursor: pointer; }
.credits p { margin-top: 8px; }
.credits a { text-decoration: underline; }

@media (max-width: 800px) {
  .hero { padding: 36px 22px 22px; }
  .hero-copy { margin-bottom: 25px; }
  .home-search { padding: 16px; }
  .destination-grid { gap: 12px; }
  .destination-card { min-height: 170px; padding: 13px; }
  .featured-list { grid-template-columns: 1fr; }
}
@media (max-width: 550px) {
  .home-main { padding-top: 12px; }
  .hero { padding: 27px 12px 12px; border-radius: 24px; }
  .hero-photo { width: 100%; object-position: 65% top; }
  .hero::after { background: linear-gradient(105deg,#221654eb,#241e6260); }
  .hero-copy { margin: 0 7px 22px; }
  .hero-copy h1 { font-size: clamp(28px, 9vw, 48px); }
  .hero-copy p { margin-top: 10px; }
  .home-search { padding: 12px; }
  .search-heading { align-items: flex-start; flex-direction: column; gap: 8px; }
  .home-search :deep(.query-form) { grid-template-columns: repeat(2,minmax(0,1fr)); gap: 8px 10px; }
  .home-search :deep(.date-field), .home-search :deep(.query-actions) { grid-column: 1 / -1; }
  .segment { grid-template-columns: 1fr 1fr; }
  .segment-name { grid-column: 1 / -1; }
  .demo-route { flex-wrap: wrap; gap: 7px; padding: 12px; }
  .home-section { margin-top: 30px; }
  .destination-grid { grid-template-columns: 1fr; }
  .destination-card { min-height: 176px; }
}
@media (prefers-reduced-motion: reduce) {
  .destination-card img { transition: none; }
}
</style>
