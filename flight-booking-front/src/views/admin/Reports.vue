<template>
  <AdminLayout>
    <h2>{{ t('数据报表') }}</h2>

    <!-- 时间范围筛选：选择日期区间后点击查询加载报表 -->
    <el-card style="margin-top: 16px">
      <el-form inline>
        <el-form-item :label="t('时间范围')">
          <el-date-picker v-model="dateRange" type="daterange" :range-separator="t('至')"
            :start-placeholder="t('开始日期')" :end-placeholder="t('结束日期')" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadReports" :loading="loading">{{ t('查询') }}</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 第一行图表：每日营收趋势（柱状图+折线图混合）+ 航班状态统计（环形饼图） -->
    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :xs="24" :sm="12">
        <el-card>
          <h3>{{ t('每日营收趋势') }}</h3>
          <div ref="revenueChartRef" style="height:320px"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12">
        <el-card>
          <h3>{{ t('航班状态统计') }}</h3>
          <div ref="statusChartRef" style="height:320px"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 第二行图表：各航空公司订单占比（标准饼图）+ 舱位销售分布（渐变色柱状图） -->
    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :xs="24" :sm="12">
        <el-card>
          <h3>{{ t('各航空公司订单占比') }}</h3>
          <div ref="airlineChartRef" style="height:320px"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12">
        <el-card>
          <h3>{{ t('舱位销售分布') }}</h3>
          <div ref="cabinChartRef" style="height:320px"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 运营数据汇总表：展示总订单数、总营收、平均票价、退票率、改签率、平均上座率 -->
    <el-card style="margin-top: 20px">
      <h3>{{ t('运营数据汇总') }}</h3>
      <el-table :data="summaryData" border style="margin-top: 12px" v-loading="loading">
        <el-table-column prop="metric" :label="t('指标')" width="200" :formatter="row => t(row.metric)" />
        <el-table-column prop="value" :label="t('数值')" width="200" />
      </el-table>
    </el-card>
  </AdminLayout>
</template>

<script setup>
import { locale, place, t } from '@/i18n'
/**
 * Reports.vue — 数据报表页面
 * ============================================
 * 功能：
 *   1. 时间范围筛选：通过日期选择器设定报表统计区间
 *   2. 4 个 ECharts 可视化图表：
 *      a. 每日营收趋势：柱状图（营收） + 折线图（订单数）双轴混合图
 *      b. 航班状态统计：环形饼图，按准点/延误/取消分类着色
 *      c. 各航空公司订单占比：标准饼图，按订单数降序排列
 *      d. 舱位销售分布：渐变色柱状图（经济舱/超级经济舱/商务舱）
 *   3. 运营数据汇总表：总订单数、总营收、平均票价、退票率、改签率、平均上座率
 *
 * 关键计算逻辑：
 *   - 上座率 = (总座位数 - 余座数) / 总座位数 × 100%
 *   - 退票率 = 已取消订单数 / 总订单数 × 100%
 *   - 改签率 = 已改签订单数 / 总订单数 × 100%
 *   - 日期过滤：截取前 10 位字符串 (YYYY-MM-DD) 进行比较，避免时间格式差异
 *
 * 使用 AdminLayout 公共后台布局组件包裹页面内容。
 * 通过 @/utils/request 封装的 axios 实例与后端 /admin/* 接口交互。
 * 图表库使用 ECharts，通过 ref 绑定 DOM 容器进行初始化。
 */
import { ref, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import AdminLayout from '@/components/AdminLayout.vue'
import request from '@/utils/request'
import * as echarts from 'echarts'

/** 报表统计的时间范围，默认覆盖一个完整月份（2026年6月-7月） */
const dateRange = ref(['2026-06-01', '2026-07-31'])
/** 全局加载状态，控制加载动画和表格 v-loading */
const loading = ref(false)

/** 每日营收趋势图表的 DOM 容器 ref */
const revenueChartRef = ref(null)
/** 航班状态统计图表的 DOM 容器 ref */
const statusChartRef = ref(null)
/** 航空公司订单占比图表的 DOM 容器 ref */
const airlineChartRef = ref(null)
/** 舱位销售分布图表的 DOM 容器 ref */
const cabinChartRef = ref(null)

/** 运营数据汇总表初始数据，查询后动态更新 */
const summaryData = ref([
  { metric: '总订单数', value: '0' },
  { metric: '总营收', value: '¥0' },
  { metric: '平均票价', value: '¥0' },
  { metric: '退票率', value: '0%' },
  { metric: '改签率', value: '0%' },
  { metric: '平均上座率', value: '0%' }
])

/** 4 个 ECharts 实例引用，用于 dispose 旧图表和 resize 响应 */
let revenueChart = null, statusChart = null, airlineChart = null, cabinChart = null
let displayedReport = null

function renderCharts() {
  if (!displayedReport) return
  const { daily, flights, orders } = displayedReport
  updateRevenueChart(daily)
  updateStatusChart(flights)
  updateAirlineChart(orders)
  updateCabinChart(orders)
}

watch(locale, renderCharts)

/** 页面挂载后自动加载报表数据 */
onMounted(() => {
  loadReports()
})

/**
 * 获取当前时间范围的过滤参数
 * end 日期补充 23:59:59，确保包含结束日当天的所有数据
 * @returns {{ start: string, end: string }} 日期过滤条件
 */
function getDateFilter() {
  const [start, end] = dateRange.value
  return { start, end: end + ' 23:59:59' }
}

/**
 * 加载所有报表数据（核心入口函数）
 * 并行请求三个后端接口获取原始数据，过滤后更新汇总表和四个图表
 */
async function loadReports() {
  loading.value = true
  try {
    // 并行获取所有原始数据：订单列表、航班列表、每日营收数据
    const [ordersRes, flightsRes, dailyRes] = await Promise.all([
      request.get('/admin/orders'),
      request.post('/flights/query', { admin: true }),
      request.get('/admin/reports/daily')
    ])

    const allOrders = ordersRes.data || []
    const allFlights = flightsRes.data?.flights || []
    const dailyData = dailyRes.data || []

    // 按日期范围过滤（只比较日期部分 YYYY-MM-DD，避免 T/空格格式差异）
    const [startDate, rawEndDate] = dateRange.value

    // 过滤订单：按 createTime 的日期部分匹配
    const orders = allOrders.filter(o => {
      const d = (o.createTime || '').slice(0, 10)
      return d >= startDate && d <= rawEndDate
    })
    // 过滤航班：按 departureTime 的日期部分匹配
    const flights = allFlights.filter(f => {
      const d = (f.departureTime || '').slice(0, 10)
      return d >= startDate && d <= rawEndDate
    })
    // 过滤每日营收数据：按 date 字段匹配
    const dailyFiltered = dailyData.filter(d => d.date >= startDate && d.date <= rawEndDate)

    // 更新汇总表（纯计算，不依赖 DOM）
    updateSummary(orders, flights)

    // 等待 Vue 完成 DOM 更新后再初始化图表
    displayedReport = { daily: dailyFiltered, flights, orders }
    await nextTick()
    renderCharts()

  } catch (e) {
    console.error('加载报表失败:', e)
  } finally {
    loading.value = false
  }
}

/**
 * 更新运营数据汇总表
 * 计算总订单数、总营收、平均票价、退票率、改签率、平均上座率
 * @param {Array} orders - 过滤后的订单列表
 * @param {Array} flights - 过滤后的航班列表
 */
function updateSummary(orders, flights) {
  const total = orders.length
  // 累加所有订单金额得到总营收
  const totalRevenue = orders.reduce((s, o) => s + (o.price || 0), 0)
  // 平均票价 = 总营收 / 总订单数（四舍五入取整）
  const avgPrice = total > 0 ? Math.round(totalRevenue / total) : 0
  // 统计各种状态的订单数量
  const cancelledCount = orders.filter(o => o.status === '已取消').length
  const changedCount = orders.filter(o => o.status === '已改签').length
  // 退票率 = 已取消订单数 / 总订单数 × 100%（保留 1 位小数）
  const refundRate = total > 0 ? (cancelledCount / total * 100).toFixed(1) : '0'
  // 改签率 = 已改签订单数 / 总订单数 × 100%（保留 1 位小数）
  const changeRate = total > 0 ? (changedCount / total * 100).toFixed(1) : '0'

  // 计算平均上座率：对每个航班计算 (总座位 - 余座) / 总座位，再取平均值
  // 总座位默认为 180（若后端未提供 totalSeats 字段）
  let occupancyRate = '0'
  if (flights.length > 0) {
    const avgRate = flights.reduce((s, f) => {
      const totalSeats = f.totalSeats || 180
      const sold = totalSeats - (f.seatsAvailable || 0) // 已售座位 = 总座位 - 余座
      return s + (sold / totalSeats * 100)
    }, 0) / flights.length
    occupancyRate = avgRate.toFixed(1)
  }

  // 更新汇总数据，使用 toLocaleString() 添加千分位分隔符
  summaryData.value = [
    { metric: '总订单数', value: total.toLocaleString(locale.value) },
    { metric: '总营收', value: '¥' + totalRevenue.toLocaleString(locale.value) },
    { metric: '平均票价', value: '¥' + avgPrice.toLocaleString(locale.value) },
    { metric: '退票率', value: refundRate + '%' },
    { metric: '改签率', value: changeRate + '%' },
    { metric: '平均上座率', value: occupancyRate + '%' }
  ]
}

/**
 * 更新每日营收趋势图表
 * 混合图：柱状图展示营收金额（左轴），折线图展示订单数量（右轴）
 * @param {Array} dailyData - 按日期聚合的营收数据 [{ date, revenue, orderCount }, ...]
 */
function updateRevenueChart(dailyData) {
  // 如果 DOM 容器不存在，跳过（页面可能已销毁）
  if (!revenueChartRef.value) return
  // 销毁旧图表实例，防止重复初始化导致的内存泄漏
  if (revenueChart) revenueChart.dispose()
  revenueChart = echarts.init(revenueChartRef.value)

  // 提取 X 轴日期标签（仅保留 MM-DD 格式以节省空间）
  const dates = dailyData.map(d => d.date.slice(5)) // MM-DD
  // 提取营收数据（柱状图）
  const revenues = dailyData.map(d => d.revenue)
  // 提取订单数数据（折线图）
  const counts = dailyData.map(d => d.orderCount)

  revenueChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: [t('营收(¥)'), t('订单数')] },
    xAxis: { data: dates.length > 0 ? dates : [t('暂无数据')] },
    // 双 Y 轴：左轴显示营收金额，右轴显示订单数量
    yAxis: [
      { type: 'value', name: t('营收(¥)') },
      { type: 'value', name: t('订单数') }
    ],
    series: [
      {
        name: t('营收(¥)'), data: revenues.length > 0 ? revenues : [0],
        type: 'bar', // 柱状图
        itemStyle: { color: '#409eff', borderRadius: [4, 4, 0, 0] } // 蓝色圆角柱
      },
      {
        name: t('订单数'), data: counts.length > 0 ? counts : [0],
        type: 'line', // 折线图
        yAxisIndex: 1, // 使用右轴
        smooth: true, // 平滑曲线
        itemStyle: { color: '#67c23a' } // 绿色折线
      }
    ]
  })
}

/**
 * 更新航班状态统计图表
 * 环形饼图，按准点/延误/取消/未知四种状态分类，每种状态有对应的颜色
 * @param {Array} flights - 过滤后的航班列表
 */
function updateStatusChart(flights) {
  if (!statusChartRef.value) return
  if (statusChart) statusChart.dispose()
  statusChart = echarts.init(statusChartRef.value)

  // 统计各状态的航班数量
  const statusCount = {}
  flights.forEach(f => {
    const s = f.status || '未知'
    statusCount[s] = (statusCount[s] || 0) + 1
  })

  // 状态与颜色的映射：准点-绿色、延误-橙色、取消-红色
  const colorMap = { '准点': '#67c23a', '延误': '#e6a23c', '取消': '#f56c6c' }
  const data = Object.entries(statusCount).map(([name, value]) => ({
    value, name: t(name === '取消' ? '已取消' : name), itemStyle: { color: colorMap[name] || '#909399' }
  }))

  statusChart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'], // 环形饼图（内半径 40%，外半径 70%）
      data: data.length > 0 ? data : [{ value: 0, name: t('暂无数据') }]
    }]
  })
}

/**
 * 更新各航空公司订单占比图表
 * 标准饼图，按订单数降序排列，过滤掉无效航司名称
 * @param {Array} orders - 过滤后的订单列表
 */
function updateAirlineChart(orders) {
  if (!airlineChartRef.value) return
  if (airlineChart) airlineChart.dispose()
  airlineChart = echarts.init(airlineChartRef.value)

  // 统计各航司的订单数量
  const airlineCount = {}
  orders.forEach(o => {
    const name = o.airlineName || ''
    // 过滤无效航司名称：空字符串或占位名称
    if (!name || name === '未知航空' || name === '未知') return
    airlineCount[name] = (airlineCount[name] || 0) + 1
  })

  // 按订单数从高到低排序，生成饼图数据
  const data = Object.entries(airlineCount)
    .sort((a, b) => b[1] - a[1])
    .map(([name, value]) => ({ value, name: place(name) }))

  airlineChart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: '65%', // 标准饼图
      data: data.length > 0 ? data : [{ value: 0, name: t('暂无数据') }]
    }]
  })
}

/**
 * 更新舱位销售分布图表
 * 渐变色柱状图，展示经济舱、超级经济舱、商务舱的订单分布
 * @param {Array} orders - 过滤后的订单列表
 */
function updateCabinChart(orders) {
  if (!cabinChartRef.value) return
  if (cabinChart) cabinChart.dispose()
  cabinChart = echarts.init(cabinChartRef.value)

  // 统计各舱位的订单数量
  const cabinCount = {}
  // 舱位 key 与中文名称的映射
  const cabinNames = { economy: '经济舱', premium: '超级经济舱', business: '商务舱' }
  orders.forEach(o => {
    const key = o.cabin || 'economy' // 默认为经济舱
    const name = cabinNames[key] || key
    cabinCount[name] = (cabinCount[name] || 0) + 1
  })

  const categories = Object.keys(cabinCount).map(name => t(name))
  const values = Object.values(cabinCount)

  cabinChart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: categories.length > 0 ? categories : [t('暂无数据')] },
    yAxis: { type: 'value' },
    series: [{
      name: t('销量'), data: values.length > 0 ? values : [0],
      type: 'bar',
      barWidth: 40,
      itemStyle: { borderRadius: [4, 4, 0, 0] }, // 顶部圆角
      // 渐变色：从深蓝渐变到浅蓝（从上到下）
      color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: '#409eff' },
        { offset: 1, color: '#79bbff' }
      ])
    }]
  })
}

/**
 * 监听浏览器窗口大小变化，自动调整所有图表尺寸
 * 确保图表在窗口缩放时自适应容器宽度
 */
function resizeCharts() {
  revenueChart?.resize()
  statusChart?.resize()
  airlineChart?.resize()
  cabinChart?.resize()
}

onMounted(() => window.addEventListener('resize', resizeCharts))
onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  revenueChart?.dispose()
  statusChart?.dispose()
  airlineChart?.dispose()
  cabinChart?.dispose()
})
</script>
