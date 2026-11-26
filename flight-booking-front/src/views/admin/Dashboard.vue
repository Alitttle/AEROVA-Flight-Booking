<template>
  <!-- 使用 AdminLayout 管理后台布局组件包裹整个仪表盘内容 -->
  <AdminLayout>
    <h2>{{ t('仪表盘') }}</h2>

    <!-- ==================== 统计卡片区域 ==================== -->
    <!-- 使用 Element Plus 栅格系统实现 4 列等宽布局，展示关键业务指标 -->
    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :xs="12" :md="6" v-for="card in statsCards" :key="card.label">
        <el-card class="stats-card" shadow="hover">
          <div class="stats-inner">
            <div>
              <!-- 指标标签（如"总订单数"） -->
              <div class="stats-label">{{ t(card.label) }}</div>
              <!-- 指标数值（如"128"） -->
              <div class="stats-value">{{ card.value }}</div>
            </div>
            <div class="stats-icon">
              <!-- 动态渲染对应的图标组件，透明度 0.2 作为背景装饰 -->
              <el-icon :size="40"><component :is="card.icon" /></el-icon>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- ==================== 图表区域 ==================== -->
    <!-- 左右各占一半宽度：左侧每日订单趋势，右侧热门航线排名 -->
    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :xs="24" :sm="12">
        <el-card>
          <h3>{{ t('每日订单趋势') }}</h3>
          <!-- ECharts 图表挂载容器：折线+柱状混合图（订单数折线 + 营收柱状图） -->
          <div ref="orderChartRef" style="height:300px"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12">
        <el-card>
          <h3>{{ t('热门航线 TOP5') }}</h3>
          <!-- ECharts 图表挂载容器：横向柱状图展示热门航线排名 -->
          <div ref="routeChartRef" style="height:300px"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- ==================== 最近订单列表区域 ==================== -->
    <el-card style="margin-top: 20px">
      <h3>{{ t('最近订单') }}</h3>
      <!-- Element Plus 表格展示最近的 5 条订单记录 -->
      <el-table :data="recentOrders" style="margin-top: 12px">
        <el-table-column prop="orderNo" :label="t('订单号')" width="180" />
        <el-table-column prop="flightNo" :label="t('航班号')" width="100" />
        <el-table-column prop="passengerName" :label="t('乘机人')" width="100" />
        <el-table-column prop="departure" :label="t('出发')" min-width="110" :formatter="row => place(row.departure)" />
        <el-table-column prop="destination" :label="t('到达')" min-width="110" :formatter="row => place(row.destination)" />
        <!-- 金额列：自定义模板添加 ¥ 前缀 -->
        <el-table-column prop="price" :label="t('金额')" width="100">
          <template #default="{ row }">¥{{ row.price }}</template>
        </el-table-column>
        <!-- 状态列：根据订单状态动态显示不同颜色的标签 -->
        <el-table-column prop="status" :label="t('状态')" min-width="168">
          <template #default="{ row }">
            <el-tag v-if="row.status === '已出票'" type="success" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '已取消'" type="danger" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '已改签'" type="primary" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '待选座'" type="warning" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else type="info" size="small">{{ t(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" :label="t('创建时间')" />
      </el-table>
    </el-card>
  </AdminLayout>
</template>

<script setup>
import { locale, place, t } from '@/i18n'
/**
 * Dashboard.vue - 管理后台仪表盘页面
 * =====================================
 * 功能说明：
 * 1. 顶部 4 个统计卡片：总订单数、用户总数、航班总数、总营收
 * 2. 每日订单趋势图：ECharts 折线图（订单数） + 柱状图（营收）双轴混合图，展示最近 7 天数据
 * 3. 热门航线 TOP5：ECharts 横向柱状图，展示最受欢迎的航线排名
 * 4. 最近订单列表：表格展示最新的 5 条订单记录（订单号、航班、乘机人、金额、状态等）
 * 5. 响应式：监听窗口 resize 事件自动调整图表尺寸
 * 6. 所有数据通过 6 个独立 API 并行加载（Promise.all）
 */

import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { Promotion, User, Document, DataAnalysis } from '@element-plus/icons-vue'
import AdminLayout from '@/components/AdminLayout.vue'
import request from '@/utils/request'
import * as echarts from 'echarts'

/** 每日订单趋势图的 DOM 容器引用 */
const orderChartRef = ref(null)
/** 热门航线排名图的 DOM 容器引用 */
const routeChartRef = ref(null)

/**
 * 统计卡片数据数组（响应式）
 * 每项包含 label（标签文字）、value（数值）、icon（图标组件）
 * 初始值均为 0/'0'，在 API 返回后动态更新
 */
const statsCards = ref([
  { label: '总订单数', value: 0, icon: Document },
  { label: '用户总数', value: 0, icon: User },
  { label: '航班总数', value: 0, icon: Promotion },
  { label: '总营收(¥)', value: '0', icon: DataAnalysis }
])

/** 最近订单列表数据（响应式），最多展示 5 条 */
const recentOrders = ref([])

/** ECharts 每日订单趋势图实例 */
let orderChart = null
/** ECharts 热门航线排名图实例 */
let routeChart = null
let dailySeries = []
let routeRanks = []

watch(locale, () => {
  renderDailyChart()
  renderRouteChart()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  orderChart?.dispose()
  routeChart?.dispose()
})

/**
 * 组件挂载生命周期钩子
 * 并行加载所有仪表盘数据，然后初始化图表并绑定窗口 resize 事件
 */
onMounted(async () => {
  window.addEventListener('resize', handleResize)
  // 并行请求所有 API，提高数据加载效率
  await Promise.all([
    fetchSummary(),
    fetchUsers(),
    fetchFlightsCount(),
    fetchDailyReport(),
    fetchRouteRank(),
    fetchRecentOrders()
  ])

})

/**
 * 获取汇总统计数据（总订单数、总营收）
 * 更新 statsCards 第 0 项（总订单数）和第 3 项（总营收）
 * @async
 */
async function fetchSummary() {
  try {
    const res = await request.get('/admin/reports/summary')
    const d = res.data
    // 更新总订单数
    statsCards.value[0].value = d.totalOrders || 0
    // 更新总营收，使用 toLocaleString 添加千分位分隔符
    statsCards.value[3].value = (d.totalRevenue || 0).toLocaleString(locale.value)
  } catch (e) {
    console.error('获取汇总数据失败:', e)
  }
}

/**
 * 获取用户总数
 * 从用户列表 API 中取数组长度作为用户总数
 * @async
 */
async function fetchUsers() {
  try {
    const res = await request.get('/admin/users')
    statsCards.value[1].value = (res.data || []).length
  } catch (e) {
    console.error('获取用户数据失败:', e)
  }
}

/**
 * 获取航班总数
 * 调用航班查询接口，传入 admin: true 表示管理员模式查询
 * @async
 */
async function fetchFlightsCount() {
  try {
    const res = await request.post('/flights/query', { admin: true })
    statsCards.value[2].value = res.data?.total || 0
  } catch (e) {
    console.error('获取航班数据失败:', e)
  }
}

/**
 * 获取每日订单报表并渲染 ECharts 混合图表
 * 图表类型：折线（订单数） + 柱状（营收），双 Y 轴
 * 展示最近 7 天的数据趋势
 * @async
 */
async function fetchDailyReport() {
  try {
    const res = await request.get('/admin/reports/daily')
    dailySeries = (res.data || []).slice(-7)
    renderDailyChart()
  } catch (e) {
    console.error('获取每日报表失败:', e)
  }
}

function renderDailyChart() {
  const recent = dailySeries
  // 分别提取日期、营收、订单数三个数组供 ECharts 使用
  const dates = recent.map(d => d.date)
  const revenues = recent.map(d => d.revenue)
  const orderCounts = recent.map(d => d.orderCount)

  if (orderChartRef.value) {
    // 如果已有旧图表实例，先销毁再重建
    if (orderChart) orderChart.dispose()
    orderChart = echarts.init(orderChartRef.value)
    orderChart.setOption({
      // 提示框：坐标轴触发模式
      tooltip: { trigger: 'axis' },
      // 图例：显示"订单数"和"营收(¥)"两个系列
      legend: { data: [t('订单数'), t('营收(¥)')] },
      // X 轴：日期（无数据时显示占位文本）
      xAxis: { data: dates.length > 0 ? dates : [t('暂无数据')] },
      // Y 轴：双轴 —— 左侧 Y 轴（订单数），右侧 Y 轴（营收）
      yAxis: [
        { type: 'value', name: t('订单数') },
        { type: 'value', name: t('营收(¥)') }
      ],
      series: [
        {
          name: t('订单数'),
          data: orderCounts.length > 0 ? orderCounts : [0],
          type: 'line',          // 折线图
          smooth: true,          // 平滑曲线
          itemStyle: { color: '#409eff' }
        },
        {
          name: t('营收(¥)'),
          data: revenues.length > 0 ? revenues : [0],
          type: 'bar',           // 柱状图
          yAxisIndex: 1,         // 绑定右侧 Y 轴
          itemStyle: { color: 'rgba(103,194,58,0.6)' }
        }
      ]
    })
  }
}

/**
 * 获取热门航线排名并渲染 ECharts 横向柱状图
 * 展示订单量最高的 TOP5 航线
 * @async
 */
async function fetchRouteRank() {
  try {
    const res = await request.get('/admin/reports/route-rank')
    routeRanks = res.data || []
    renderRouteChart()
  } catch (e) {
    console.error('获取航线排名失败:', e)
  }
}

function renderRouteChart() {
  const data = routeRanks
  // 提取航线名称和对应的订单数
  const routes = data.map(d => d.route.split('-').map(city => place(city)).join(' → '))
  const counts = data.map(d => d.orderCount)

  if (routeChartRef.value) {
    // 如果已有旧图表实例，先销毁再重建
    if (routeChart) routeChart.dispose()
    routeChart = echarts.init(routeChartRef.value)
    routeChart.setOption({
      // 提示框：坐标轴触发 + 阴影指示器
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      // X 轴为数值轴（订单数量）
      xAxis: { type: 'value' },
      // Y 轴为类目轴（航线名称），从上到下排列
      yAxis: {
        type: 'category',
        data: routes.length > 0 ? routes : [t('暂无数据')]
      },
      series: [{
        data: counts.length > 0 ? counts : [0],
        type: 'bar',
        // 柱状条右侧圆角
        itemStyle: { color: '#409eff', borderRadius: [0, 4, 4, 0] }
      }]
    })
  }
}

/**
 * 获取最近订单列表
 * 从管理端订单 API 中取前 5 条记录
 * @async
 */
async function fetchRecentOrders() {
  try {
    const res = await request.get('/admin/orders')
    // 只展示最近 5 条订单
    recentOrders.value = (res.data || []).slice(0, 5)
  } catch (e) {
    console.error('获取订单列表失败:', e)
  }
}

/**
 * 窗口大小变化时的回调函数
 * 调用 ECharts 实例的 resize 方法自适应新尺寸
 * 确保图表在浏览器缩放时不会变形
 */
function handleResize() {
  if (orderChart) orderChart.resize()
  if (routeChart) routeChart.resize()
}
</script>

<style scoped>
/* 统计卡片内部：左右布局，图标在右侧 */
.stats-card .stats-inner {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
/* 统计指标标签：灰色小字 */
.stats-label {
  font-size: 14px;
  color: #909399;
}
/* 统计数值：大号加粗 */
.stats-value {
  font-size: 28px;
  font-weight: bold;
  color: #303133;
  margin: 8px 0;
}
/* 统计图标：低透明度作为背景装饰，主题色蓝色 */
.stats-icon {
  opacity: 0.2;
  color: #409eff;
}
</style>
