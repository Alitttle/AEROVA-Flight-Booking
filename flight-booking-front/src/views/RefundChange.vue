<template>
  <div>
    <NavBar />
    <div class="page-container">
      <!-- 返回按钮：使用 router.back() 返回上一页 -->
      <el-button text @click="$router.back()" style="margin-bottom: 16px">
        <el-icon><ArrowLeft /></el-icon> {{ t('返回') }}
      </el-button>

      <!-- 根据操作类型动态显示标题："申请退票" 或 "申请改签" -->
      <h2>{{ t(type === 'refund' ? '申请退票' : '申请改签') }}</h2>

      <!-- 骨架屏：数据加载中时显示占位卡片，提升用户体验 -->
      <el-skeleton :loading="loading" animated>
        <template #template>
          <el-skeleton-item variant="card" style="height:300px" />
        </template>

        <template #default>
          <el-alert v-if="orderError" :title="t(orderError)" type="error" :closable="false" show-icon />
          <el-button v-if="orderError" class="retry-button" @click="loadOrder">{{ t('重试加载订单') }}</el-button>
          <template v-if="order">
          <!-- ==================== 原订单信息展示区域 ==================== -->
          <!-- 使用 Element Plus 的描述列表组件展示原订单的完整信息 -->
          <el-card style="margin-top: 16px">
            <h3>{{ t('原订单信息') }}</h3>
            <dl class="order-summary">
              <div v-for="[label, value] in orderSummary" :key="label">
                <dt>{{ t(label) }}</dt>
                <dd>{{ value || '—' }}</dd>
              </div>
            </dl>
          </el-card>

          <!-- ==================== 改签专属：选择新航班区域 ==================== -->
          <!-- 仅在 type === 'change'（改签模式）下显示 -->
          <el-card v-if="type === 'change'" style="margin-top: 16px">
            <h3>{{ t('选择改签航班') }}</h3>
            <el-form inline style="margin-top: 12px">
              <el-form-item :label="t('改签日期')">
                <!-- 日期选择器：只能选择今天及之后的日期（通过 disabledDate 限制） -->
                <el-date-picker v-model="changeDate" type="date" :placeholder="t('选择日期')"
                  value-format="YYYY-MM-DD" :disabled-date="disabledDate" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" @click="searchChangeFlights" :loading="searching">
                  {{ t('查询可改签航班') }}
                </el-button>
              </el-form-item>
            </el-form>
            <!-- 改签航班列表：使用单选按钮组让用户选择目标航班 -->
            <div v-if="changeFlights.length > 0" style="margin-top: 12px">
              <el-radio-group v-model="selectedChangeFlight" class="change-flight-list">
                <div v-for="f in changeFlights" :key="f.id" class="change-flight-item">
                  <el-radio :value="f.id">
                    <span class="cf-airline">{{ place(f.airlineName) }} {{ f.flightNo }}</span>
                    <span class="cf-time">{{ f.departureTime }} → {{ f.arrivalTime }}</span>
                    <span class="cf-price">¥{{ f.price }}</span>
                    <span class="cf-diff" v-if="f.price > order.price">{{ t('（补差价 ¥{amount}）', { amount: f.price - order.price }) }}</span>
                    <span class="cf-diff" v-else-if="f.price < order.price">{{ t('（低价航班，差价不退）') }}</span>
                    <span class="cf-diff" v-else>{{ t('（同价）') }}</span>
                  </el-radio>
                </div>
              </el-radio-group>
            </div>
          </el-card>

          <!-- ==================== 费用明细区域 ==================== -->
          <!-- 退票和改签共用此卡片，根据 type 显示不同的费用计算逻辑 -->
          <el-card style="margin-top: 16px">
            <h3>{{ t('费用明细') }}</h3>
            <div class="fee-breakdown">
              <!-- 原票价：无论退票还是改签都显示 -->
              <div class="fee-row">
                <span>{{ t('原票价') }}</span>
                <span>¥{{ refundQuote?.originalPrice ?? order.price }}</span>
              </div>

              <!-- ========== 退票费用明细 ========== -->
              <template v-if="type === 'refund' && refundQuote">
                <div class="fee-row">
                  <span>{{ t('退票手续费（{rate}%）', { rate: refundQuote.feeRate }) }}</span>
                  <span class="fee-minus">-¥{{ refundQuote.refundFee }}</span>
                </div>
                <el-divider />
                <div class="fee-row total">
                  <span>{{ t('预计退款金额') }}</span>
                  <span class="refund-amount">¥{{ refundQuote.refundAmount }}</span>
                </div>
              </template>
              <p v-if="quoteLoading" role="status">{{ t('正在获取退票报价…') }}</p>
              <el-alert v-if="quoteError" :title="apiError(quoteError, '无法获取退票报价，请重试。')" type="error" :closable="false" show-icon />
              <el-button v-if="quoteError" class="retry-button" @click="loadRefundQuote">{{ t('重试报价') }}</el-button>
              <el-alert v-if="quoteUpdated" :title="t('退票报价已更新，请核对新金额后再确认。')" type="warning" :closable="false" show-icon />

              <!-- ========== 改签费用明细 ========== -->
              <template v-if="type === 'change'">
                <div class="fee-row">
                  <span>{{ t('改签手续费') }}</span>
                  <span class="fee-minus">-¥{{ changeFee }}</span>
                </div>
                <!-- 只有选择了目标航班后才显示差价信息 -->
                <div v-if="selectedChangeFlight">
                  <!-- 新航班价格更高：需补差价 -->
                  <div class="fee-row" v-if="changePriceDiff > 0">
                    <span>{{ t('航班差价（补）') }}</span>
                    <span class="fee-minus">-¥{{ changePriceDiff }}</span>
                  </div>
                  <div class="fee-row" v-else-if="changePriceDiff < 0">
                    <span>{{ t('新航班价格较低，差价不退') }}</span>
                  </div>
                </div>
                <el-divider />
                <!-- 预计应付 = 改签手续费 + 需补的差价（差价为负数时不加） -->
                <div class="fee-row total">
                  <span>{{ t('预计应付') }}</span>
                  <span class="refund-amount">¥{{ Math.max(0, changeTotalPay) }}</span>
                </div>
              </template>
            </div>

            <el-button type="primary" size="large" @click="handleConfirm" :loading="confirming"
              :disabled="type === 'refund' ? !refundQuote : !selectedChangeFlight"
              style="width: 100%; margin-top: 16px;">
              {{ t(type === 'refund' ? '确认退票' : '确认改签') }}
            </el-button>
          </el-card>
          </template>
        </template>
      </el-skeleton>
    </div>
  </div>
</template>

<script setup>
import { t, place } from '@/i18n'
/**
 * RefundChange.vue - 退票/改签页面
 * ==================================
 * 功能说明：
 * 1. 支持退票和改签两种操作模式，通过路由 query 参数 type 区分（refund / change）
 * 2. 展示原订单的完整信息（订单编号、航班、乘机人、票价等）
 * 3. 退票模式：显示手续费率和预计退款金额，确认后退票
 * 4. 改签模式：支持按日期查询可选航班、选择目标航班、显示差价和总费用
 * 5. 退票金额以服务端报价为准
 * 6. 确认操作前弹出二次确认对话框，防止误操作
 */

import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import NavBar from '@/components/NavBar.vue'
import request, { apiError } from '@/utils/request'

/** 当前路由信息，用于获取 query 参数 */
const route = useRoute()
/** Vue Router 实例，用于操作完成后的页面跳转 */
const router = useRouter()

/** 页面加载状态：true 表示正在加载原订单数据，显示骨架屏 */
const loading = ref(true)
/** 确认操作提交中状态：防止重复点击确认按钮 */
const confirming = ref(false)
/** 改签航班查询中状态：控制查询按钮的 loading 动画 */
const searching = ref(false)

/**
 * 计算属性：当前操作类型
 * 从路由 query 参数中获取 type，默认为 'refund'（退票）
 * @returns {string} 'refund' 或 'change'
 */
const type = computed(() => route.query.type || 'refund')
const order = ref(null)
const orderError = ref('')
const refundQuote = ref(null)
const quoteLoading = ref(false)
const quoteError = ref('')
const quoteUpdated = ref(false)
const orderSummary = computed(() => [
  ['订单编号', order.value.orderNo], ['订单状态', t(order.value.status)],
  ['航班号', order.value.flightNo], ['航空公司', place(order.value.airlineName)],
  ['出发地', place(order.value.departure)], ['目的地', place(order.value.destination)],
  ['出发时间', order.value.departureTime], ['到达时间', order.value.arrivalTime],
  ['乘机人', order.value.passengerName], ['座位号', order.value.seatNo]
])

// ==================== 改签相关数据 ====================

/** 用户选择的改签目标日期 */
const changeDate = ref('')
/** 查询到的可改签航班列表 */
const changeFlights = ref([])
/** 用户选中的目标改签航班 ID */
const selectedChangeFlight = ref(null)

const changeFee = computed(() => Math.trunc(order.value.price * 5 / 100))

/**
 * 计算属性：改签航班价格差
 * 正数表示新航班更贵（需补差价），负数表示更便宜，0 表示同价
 * @returns {number} 价格差（元），未选航班时返回 0
 */
const changePriceDiff = computed(() => {
  if (!selectedChangeFlight.value) return 0
  const flight = changeFlights.value.find(f => f.id === selectedChangeFlight.value)
  return flight ? flight.price - order.value.price : 0
})

/**
 * 计算属性：改签总需支付金额
 * 总费用 = 改签手续费 + 需补的差价（差价 <= 0 时不增加）
 * @returns {number} 改签总费用（元）
 */
const changeTotalPay = computed(() => {
  return changeFee.value + Math.max(0, changePriceDiff.value)
})

/**
 * 日期选择器的禁用日期判断函数
 * 禁用今天之前的日期，确保改签只能选择未来日期
 * @param {Date} time - 要判断的日期对象
 * @returns {boolean} true 表示禁用该日期
 */
function disabledDate(time) {
  // Date.now() - 86400000 = 昨天的时间戳，即禁用昨天及之前的日期
  return time.getTime() < Date.now() - 86400000
}

async function loadOrder() {
  loading.value = true
  orderError.value = ''
  order.value = null
  try {
    if (!/^\d+$/.test(route.query.orderId ?? '')) throw new Error('订单编号无效')
    const res = await request.get(`/orders/${route.query.orderId}`)
    if (!res.data) throw new Error('订单不存在')
    order.value = res.data
    if (type.value === 'refund') loadRefundQuote()
  } catch {
    orderError.value = '无法加载订单，请重试或返回我的订单。'
  } finally {
    loading.value = false
  }
}

async function loadRefundQuote() {
  refundQuote.value = null
  quoteLoading.value = true
  quoteError.value = ''
  quoteUpdated.value = false
  try {
    const res = await request.get(`/orders/${order.value.id}/refund-quote`)
    refundQuote.value = res.data
  } catch (error) {
    quoteError.value = error.code === 400 || error.code === 404
      ? error.message
      : '无法获取退票报价，请重试。'
  } finally {
    quoteLoading.value = false
  }
}

onMounted(loadOrder)

/**
 * 查询可改签航班
 * 根据原订单的出发地、目的地和用户选择的改签日期查询可选航班
 * 查询前校验日期是否已选择，查询后清空之前的选中状态
 * @async
 */
async function searchChangeFlights() {
  if (!changeDate.value) {
    ElMessage.warning(t('请先选择改签日期'))
    return
  }
  searching.value = true
  try {
    const res = await request.post('/flights/query', {
      departure: order.value.departure,
      destination: order.value.destination,
      date: changeDate.value
    })
    changeFlights.value = res.data?.flights || []
    // 查询出新航班列表后，清空之前的选中状态
    selectedChangeFlight.value = null
  } catch (e) {
    ElMessage.error(t('查询失败'))
  } finally {
    searching.value = false
  }
}

/**
 * 处理退票/改签的确认操作
 * 流程：
 * 1. 弹出二次确认对话框，展示费用明细
 * 2. 用户确认后调用对应的后端 API
 * 3. 成功后提示并跳转回订单列表
 * 4. 用户取消则不执行任何操作
 * @async
 */
async function handleConfirm() {
  const isRefund = type.value === 'refund'
  const quote = refundQuote.value
  if (confirming.value || (isRefund ? !quote : !selectedChangeFlight.value)) return
  confirming.value = true
  try {
    await ElMessageBox.confirm(
      isRefund
        ? t('确认退票？预计退还 ¥{amount}（扣除 ¥{fee} 手续费）', { amount: quote.refundAmount, fee: quote.refundFee })
        : t('确认改签？需支付 ¥{amount}', { amount: changeTotalPay.value }),
      t(isRefund ? '确认退票' : '确认改签'),
      { confirmButtonText: t('确认'), cancelButtonText: t('取消'), type: 'warning' }
    )
    if (isRefund) {
      const res = await request.post('/orders/refund', {
        orderId: order.value.id,
        expectedRefundAmount: quote.refundAmount
      })
      ElMessage.success(t('退票成功，退款金额 ¥{amount}', { amount: res.data.refundAmount }))
    } else {
      await request.post('/orders/change', { orderId: order.value.id, newFlightId: selectedChangeFlight.value })
      ElMessage.success(t('改签成功'))
    }
    router.push('/my-orders')
  } catch (error) {
    if (isRefund && error !== 'cancel' && error !== 'close') {
      await loadRefundQuote()
      quoteUpdated.value = Boolean(refundQuote.value && refundQuote.value.refundAmount !== quote.refundAmount)
    }
  } finally {
    confirming.value = false
  }
}
</script>

<style scoped>
.order-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 20px;
  margin-top: 16px;
}
.order-summary dt { font-size: 13px; color: #606266; }
.order-summary dd { margin-top: 4px; overflow-wrap: anywhere; }

/* 费用明细容器 */
.fee-breakdown {
  padding: 12px 0;
}
/* 费用行：左右两端对齐 */
.fee-row {
  display: flex;
  justify-content: space-between;
  padding: 6px 0;
  font-size: 14px;
  color: #606266;
}
/* 总计行：字号更大、加粗 */
.fee-row.total {
  font-size: 16px;
  font-weight: bold;
  color: #303133;
}
/* 费用减少（扣款）用红色表示 */
.fee-minus { color: #f56c6c; }
.retry-button { margin-top: 12px; }
/* 退款/应付金额：大号绿色加粗醒目显示 */
.refund-amount {
  font-size: 24px;
  color: #67c23a;
  font-weight: bold;
}

/* 改签航班列表：纵向排列，间距 8px */
.change-flight-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
/* 单个改签航班选项：浅灰背景、圆角卡片 */
.change-flight-item {
  padding: 12px;
  background: #f5f7fa;
  border-radius: 8px;
  display: flex;
  align-items: center;
  gap: 16px;
}
/* 航司名称和航班号加粗 */
.cf-airline {
  font-weight: bold;
  margin: 0 8px;
}
/* 航班时间 */
.cf-time {
  color: #606266;
  margin: 0 8px;
}
/* 航班票价：红色加粗 */
.cf-price {
  color: #f56c6c;
  font-weight: bold;
  margin: 0 8px;
}
/* 价格差异提示：橙色小号字 */
.cf-diff {
  color: #e6a23c;
  font-size: 12px;
}

@media (max-width: 600px) {
  .change-flight-item { width: 100%; }
  .change-flight-item :deep(.el-radio) { height: auto; white-space: normal; }
  .change-flight-item :deep(.el-radio__label) { display: flex; flex-wrap: wrap; gap: 4px; }
  .fee-row { align-items: center; gap: 12px; }
}
</style>
