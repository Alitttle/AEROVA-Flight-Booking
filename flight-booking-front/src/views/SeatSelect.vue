<template>
  <div>
    <NavBar />
    <main class="page-container seat-page">
      <BookingSteps :current="3" />
      <el-button text class="back-action" @click="goBack">
        <el-icon><ArrowLeft /></el-icon> {{ t('返回') }}
      </el-button>
      <header class="seat-header">
        <h1>{{ t('选择座位') }}</h1>
        <p>{{ t('请为每位乘机人选择座位。') }}</p>
      </header>

      <div v-if="loading" class="seat-panel" role="status">{{ t('正在载入座位图…') }}</div>
      <div v-else class="seat-layout" :class="{ premium: selectedCabin !== 'economy' }">
        <section class="seat-panel seat-map-card" :aria-label="t('座位图')">
          <div class="seat-card-head">
            <h2>{{ t('{cabin}座位图', { cabin: cabinLabel(selectedCabin) }) }}</h2>
            <span v-if="passengers.length" class="seat-timer">{{ t('剩余 {time}', { time: formatCountdown(countdown) }) }}</span>
          </div>

          <div v-if="passengers.length" class="passenger-tabs">
            <el-radio-group v-model="currentPassengerIndex" :aria-label="t('为乘机人选座')">
              <el-radio-button v-for="(p, i) in passengers" :key="i" :value="i">
                {{ p.name || t('乘机人 {number}', { number: i + 1 }) }}<span v-if="p.assignedSeat"> · {{ p.assignedSeat }}</span>
              </el-radio-button>
            </el-radio-group>
          </div>

          <div class="legend" :aria-label="t('座位图例')">
            <span class="legend-item"><span class="dot available" aria-hidden="true"></span> {{ t('可选') }}</span>
            <span class="legend-item"><span class="dot selected" aria-hidden="true"></span> {{ t('已选') }}</span>
            <span class="legend-item"><span class="dot sold" aria-hidden="true"></span> {{ t('已售') }}</span>
            <span class="legend-item"><span class="dot blocked" aria-hidden="true"></span> {{ t('不可选') }}</span>
          </div>

          <div v-if="cabinRows.length" class="airplane-body">
            <p class="cockpit">{{ t('机头方向') }}</p>
            <div class="seat-rows">
              <div v-for="row in cabinRows" :key="row.row" class="seat-row">
                <span class="row-label" aria-hidden="true">{{ row.row }}</span>
                <div class="seat-group">
                  <template v-for="(group, index) in [row.left, row.right]" :key="index">
                    <span v-if="index" class="aisle" aria-hidden="true"></span>
                    <button v-for="seat in group" :key="seat.id" type="button"
                      :class="['seat', `seat-${seatState(seat)}`]"
                      :disabled="seat.status === 'sold' || seat.blocked || !passengers[currentPassengerIndex]"
                      :aria-label="seatDescription(seat)"
                      :aria-pressed="passengers[currentPassengerIndex]?.assignedSeatId === seat.id"
                      :title="seatDescription(seat)"
                      @click="selectSeat(seat)">{{ seat.label }}</button>
                  </template>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="seat-empty" role="status">
            <p>{{ t(seatLoadError || '当前没有可显示的座位。') }}</p>
            <el-button v-if="seatLoadError && flightId" @click="loadSeatMap(flightId)">{{ t('重试') }}</el-button>
          </div>
        </section>

        <aside class="seat-panel seat-summary" :aria-label="t('已选座位')">
          <h2>{{ t('座位确认') }}</h2>
          <p v-if="passengers.length" class="seat-progress" aria-live="polite">
            {{ t('已为 {assigned} / {total} 位乘机人选座', { assigned: passengers.filter(p => p.assignedSeatId).length, total: passengers.length }) }}
          </p>
          <div v-for="(p, i) in passengers" :key="i" class="assign-row">
            <span>{{ p.name || t('乘机人 {number}', { number: i + 1 }) }}<small>{{ typeLabel(p.type) }}</small></span>
            <strong v-if="p.assignedSeat">{{ p.assignedSeat }}</strong>
            <span v-else class="unassigned">{{ t('未选择') }}</span>
          </div>
          <div v-if="bookingData?.totalPrice != null" class="assign-row total-row">
            <span>{{ t('预估总价') }}</span><strong>¥{{ bookingData.totalPrice }}</strong>
          </div>
          <p v-if="seatSubmitError" class="seat-error" role="alert">{{ apiError(seatSubmitError, '暂时无法确认座位，请重试。') }}</p>
          <el-button class="seat-cta" type="primary" size="large" @click="confirmSeats" :loading="confirming"
            :disabled="!passengers.length || !allAssigned || countdown <= 0">
            {{ t('确认座位并跳转支付') }}
          </el-button>
        </aside>
      </div>
    </main>
  </div>
</template>


<script setup>
import { t } from '@/i18n'
/**
 * SeatSelect.vue - 选座页面
 *
 * 【功能描述】
 * 实现航班座位可视化选择，核心功能包括：
 * - 飞机座位图渲染：根据舱位类型（经济/超级经济/商务）动态展示座位布局
 * - 座位状态管理：可选（绿色）、已选（蓝色）、已售（红色）、不可选（灰色：紧急出口等）
 * - 多乘机人选座：通过乘机人切换器为每位乘机人独立选座
 * - 乘客间互斥：已选座位不能被其他乘机人重复选择
 * - 儿童自动相邻分配：成人为儿童关联的家长选座时，自动查找同排同侧相邻可用座位
 * - 5分钟倒计时：超时自动取消订单并跳转订单列表
 * - 座位确认提交：确认所有乘机人选座后创建订单、确认座位并跳转支付
 *
 * 【页面路由】
 * 路径：/seat-select/:flightId（从预订页进入）或 /seat-select/:orderId（从订单页进入）
 * 入参：route.query.from === 'booking' 时从 sessionStorage 读取 bookingData
 *       否则从 route.params.orderId 加载已有订单信息
 * 跳转：确认后跳转 /payment/{orderId}
 */
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import BookingSteps from '@/components/BookingSteps.vue'
import NavBar from '@/components/NavBar.vue'
import request, { apiError } from '@/utils/request'

/** 当前路由实例 */
const route = useRoute()
/** 路由器实例 */
const router = useRouter()
/** 座位确认提交中状态，防止重复提交 */
const confirming = ref(false)
/** 页面加载状态 */
const loading = ref(true)
const seatLoadError = ref('')
const seatSubmitError = ref('')

// ==================== 乘机人与座位数据 ====================

/**
 * 乘机人列表，每个元素包含：
 * - name: 姓名
 * - type: 类型（adult/child/infant）
 * - assignedSeat: 已选座位号（如 "12A"），空字符串表示未选
 * - assignedSeatId: 已选座位的数据库ID
 * - linkedTo: 儿童/婴儿关联的成人索引
 * - linkedChild: 成人关联的儿童索引
 */
const passengers = ref([])
/** 当前正在选座的乘机人在列表中的索引 */
const currentPassengerIndex = ref(0)
/** 经济舱座位行数据 */
const economyRows = ref([])
/** 超级经济舱座位行数据 */
const premiumRows = ref([])
/** 商务舱（头等舱）座位行数据 */
const firstClass = ref([])
/** 当前航班ID */
const flightId = ref(null)
/** 当前选中的舱位类型 */
const selectedCabin = ref('economy')
const cabinRows = computed(() => {
  if (selectedCabin.value === 'business') return firstClass.value
  if (selectedCabin.value === 'premium') return premiumRows.value
  return economyRows.value
})
/** 选座倒计时秒数，初始300秒（5分钟） */
const countdown = ref(300)
/** 倒计时定时器引用 */
const countdownTimer = ref(null)
/** 订单ID，从预订流程创建订单后获取 */
const orderId = ref(null)
/** 从 sessionStorage 读取的预订数据 */
const bookingData = ref(null)
/** 是否正在返回上一页（阻止组件卸载时自动创建订单） */
const isReturning = ref(false)

// ==================== 数据加载逻辑 ====================

/**
 * 从 sessionStorage 加载预订数据（从预订页进入时的场景）
 *
 * 流程：
 * 1. 读取 sessionStorage 中的 bookingData
 * 2. 构建乘机人列表（附加座位信息字段）
 * 3. 建立儿童/婴儿与成人的双向关联关系（linkedTo/linkedChild）
 *    用于后续自动相邻座位分配
 * 4. 加载座位图
 * 5. 启动选座倒计时
 */
async function loadBookingData() {
  const dataStr = sessionStorage.getItem('bookingData')
  if (dataStr) {
    bookingData.value = JSON.parse(dataStr)
    flightId.value = bookingData.value.flightId
    selectedCabin.value = bookingData.value.cabin || 'economy'
    // 将预订数据中的乘机人转换为选座用的乘机人结构
    passengers.value = bookingData.value.passengers.map(p => ({
      name: p.name,
      type: p.type,
      assignedSeat: '',
      assignedSeatId: null,
      orderId: null
    }))

    // 建立儿童/婴儿与成人的关联关系
    // 每个儿童/婴儿与最近的成人绑定，用于后续自动分配相邻座位
    const adultIndices = []
    passengers.value.forEach((p, i) => {
      if (p.type === 'adult') adultIndices.push(i)
    })
    passengers.value.forEach((p, i) => {
      if (p.type === 'child' || p.type === 'infant') {
        let nearestAdult = -1
        // 向前查找最近的成人
        for (let j = i - 1; j >= 0; j--) {
          if (passengers.value[j].type === 'adult') { nearestAdult = j; break }
        }
        // 向前未找到则向后查找
        if (nearestAdult === -1) {
          for (let j = i + 1; j < passengers.value.length; j++) {
            if (passengers.value[j].type === 'adult') { nearestAdult = j; break }
          }
        }
        // 建立双向关联
        if (nearestAdult >= 0) {
          p.linkedTo = nearestAdult
          passengers.value[nearestAdult].linkedChild = i
        }
      }
    })
    await loadSeatMap(flightId.value)
    startCountdown()
  }
}

/**
 * 从已存在的订单信息加载乘机人和座位数据（从订单页进入时的场景）
 *
 * 流程：
 * 1. 获取指定订单详情
 * 2. 获取所有订单，找到同一订单号的乘机人
 * 3. 构建乘机人列表并恢复已选座位
 * 4. 建立儿童/婴儿与成人的关联关系
 * 5. 加载座位图
 *
 * @param {number|string} orderIdParam - 订单ID
 */
async function loadOrderInfo(orderIdParam) {
  try {
    const res = await request.get(`/orders/${orderIdParam}`)
    const allOrders = await request.get('/orders')
    const myOrder = res.data
    if (myOrder) {
      orderId.value = orderIdParam
      flightId.value = myOrder.flightId
      selectedCabin.value = myOrder.cabin || 'economy'
      // 查找同一订单号的所有乘机人订单
      const sameOrderPassengers = (allOrders.data || allOrders || []).filter(o => o.orderNo === myOrder.orderNo)
      if (sameOrderPassengers.length > 0) {
        passengers.value = sameOrderPassengers.map(p => ({
          name: p.passengerName,
          type: p.passengerType,
          assignedSeat: p.seatNo || '',
          assignedSeatId: p.seatId || null,
          orderId: p.id
        }))
      } else {
        passengers.value = [{
          name: myOrder.passengerName,
          type: myOrder.passengerType,
          assignedSeat: myOrder.seatNo || '',
          assignedSeatId: myOrder.seatId || null,
          orderId: myOrder.id
        }]
      }

      // 建立儿童/婴儿与成人的关联关系
      const adultIndices = []
      passengers.value.forEach((p, i) => {
        if (p.type === 'adult') adultIndices.push(i)
      })
      passengers.value.forEach((p, i) => {
        if (p.type === 'child' || p.type === 'infant') {
          let nearestAdult = -1
          for (let j = i - 1; j >= 0; j--) {
            if (passengers.value[j].type === 'adult') { nearestAdult = j; break }
          }
          if (nearestAdult === -1) {
            for (let j = i + 1; j < passengers.value.length; j++) {
              if (passengers.value[j].type === 'adult') { nearestAdult = j; break }
            }
          }
          if (nearestAdult >= 0) {
            p.linkedTo = nearestAdult
            passengers.value[nearestAdult].linkedChild = i
          }
        }
      })

      await loadSeatMap(flightId.value)
    }
  } catch (e) {
    ElMessage.error(t('加载订单信息失败'))
  } finally {
    loading.value = false
  }
}

/**
 * 组件挂载时的入口逻辑
 *
 * 根据进入页面的来源执行不同初始化：
 * - 来自预订页（from=booking）：从 sessionStorage 加载 bookingData
 * - 来自订单页：根据路由参数 orderId 加载已有订单信息
 */
onMounted(async () => {
  const isFromBooking = route.query.from === 'booking'
  if (isFromBooking) {
    await loadBookingData()
  } else {
    const orderIdParam = route.params.orderId
    if (orderIdParam) {
      await loadOrderInfo(orderIdParam)
    }
  }
  loading.value = false
})

/**
 * 创建待选座订单（未选座时离开页面自动调用）
 * 将 bookingData 提交到后端，生成订单记录
 */
async function createPendingOrder() {
  if (!bookingData.value) return
  try {
    const res = await request.post('/orders/create', {
      flightId: bookingData.value.flightId,
      cabin: bookingData.value.cabin,
      passengers: bookingData.value.passengers,
      contact: bookingData.value.contact,
      totalPrice: bookingData.value.totalPrice
    })
    orderId.value = res.data.orderId
    ElMessage.info(t('订单已保存，请在订单列表继续操作'))
  } catch (e) {
    console.error('创建待选座订单失败:', e)
  }
}

/**
 * 组件卸载时的清理逻辑
 * 1. 清除倒计时定时器
 * 2. 如果是从页面返回（非确认提交），且已有预订数据但未创建订单，则自动创建待选座订单
 * 3. 清除 sessionStorage 中的临时数据
 */
onUnmounted(() => {
  if (countdownTimer.value) {
    clearInterval(countdownTimer.value)
  }
  if (!isReturning.value && bookingData.value && !orderId.value) {
    createPendingOrder()
  }
  sessionStorage.removeItem('bookingData')
})

// ==================== 座位图加载 ====================

/**
 * 加载航班座位图并生成按舱位分类的行/列结构
 *
 * 座位图数据结构：
 * - 后端返回 cabins 数组，每个 cabin 包含 rows
 * - 每行有 row 编号和 seats 数组
 * - 每个座位包含：id、seatCol（列字母）、row（排号）、status（available/sold/blocked）
 *   isWindow（靠窗）、isAisle（靠过道）、price（选座费）
 *
 * 座位按列字母分为左右两组：
 * - 左组：列字母 A-C（colCode <= 67，即 'C' 的 ASCII）
 * - 右组：列字母 D 及之后
 *
 * 最终按舱位类型分类为 economyRows、premiumRows、firstClass 三个数组
 *
 * @param {number|string} fId - 航班ID
 * @returns {Promise<void>} 加载完成后的 Promise
 */
function loadSeatMap(fId) {
  seatLoadError.value = ''
  return new Promise((resolve) => {
    request.get(`/flight/${fId}/seats`).then(res => {
      const cabins = res.data?.cabins || []
      const eco = []
      const premium = []
      const biz = []

      for (const cabin of cabins) {
        const rows = cabin.rows || []
        for (const rowData of rows) {
          const rowNum = rowData.row
          const seats = rowData.seats || []
          const left = []
          const right = []

          for (const seat of seats) {
            const col = seat.seatCol
            const colCode = col.charCodeAt(0)
            // 列字母 A-C（ASCII <= 67）为左侧，其余为右侧
            const isLeft = colCode <= 67
            // 格式化座位对象，统一字段名并补充辅助属性
            const formattedSeat = {
              id: seat.id,
              label: col,                       // 列字母，如 "A"
              row: rowNum,                      // 排号，如 12
              col: col,                         // 列字母
              position: isLeft ? 'left' : 'right', // 所属侧
              isWindow: seat.isWindow === 1 || seat.isWindow === true,  // 是否靠窗
              isAisle: seat.isAisle === 1 || seat.isAisle === true,     // 是否靠过道
              status: seat.status,              // 座位状态：available/sold/blocked
              blocked: seat.status === 'blocked', // 是否被阻挡（紧急出口等）
              price: seat.price || 0,
              cabin: cabin.type                 // 所属舱位类型
            }
            if (isLeft) {
              left.push(formattedSeat)
            } else {
              right.push(formattedSeat)
            }
          }

          // 构建行对象：包含排号和左右座位数组
          const rowObj = { row: rowNum, left, right }
          // 按舱位类型将行分配到对应的数组
          if (cabin.type === 'business') {
            biz.push(rowObj)
          } else if (cabin.type === 'premium') {
            premium.push(rowObj)
          } else {
            eco.push(rowObj)
          }
        }
      }

      // 更新响应式数据，触发座位图重新渲染
      economyRows.value = eco
      premiumRows.value = premium
      firstClass.value = biz
      resolve()
    }).catch(() => {
      seatLoadError.value = '无法载入座位图，请重试。'
      resolve()
    })
  })
}

// ==================== 倒计时逻辑 ====================

/**
 * 启动5分钟选座倒计时
 *
 * 每秒减1，归零时清除定时器并跳转到订单列表
 * 提示用户订单已超时
 */
function startCountdown() {
  countdownTimer.value = setInterval(() => {
    if (countdown.value > 0) {
      countdown.value--
    } else {
      clearInterval(countdownTimer.value)
      ElMessage.warning(t('订单已超时，请重新预订'))
      router.push('/my-orders')
    }
  }, 1000)
}

/**
 * 格式化倒计时为 MM:SS 显示格式
 * @param {number} seconds - 剩余秒数
 * @returns {string} 格式化后的时间字符串，如 "04:15"
 */
function formatCountdown(seconds) {
  const mins = Math.floor(seconds / 60)
  const secs = seconds % 60
  return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`
}

// ==================== 导航逻辑 ====================

/**
 * 返回上一页
 * 设置 isReturning 标记，避免组件卸载时自动创建订单
 * 同时设置 sessionStorage 标记，让预订页恢复表单缓存
 */
function goBack() {
  isReturning.value = true
  sessionStorage.setItem('returningFromSeatSelect', 'true')
  router.back()
}

// ==================== 座位样式与选择逻辑 ====================

function seatState(seat) {
  if (seat.status === 'sold') return 'sold'
  if (seat.blocked) return 'blocked'
  return passengers.value.some(p => p.assignedSeatId === seat.id) ? 'selected' : 'available'
}

function seatDescription(seat) {
  const state = { available: '可选', sold: '已售', blocked: '不可选', selected: '已选' }[seatState(seat)]
  const position = seat.isWindow ? '，靠窗' : seat.isAisle ? '，靠过道' : ''
  return t('{seat} 座位，{state}{position}', { seat: `${seat.row}${seat.col}`, state: t(state), position: t(position) })
}

/**
 * 获取所有舱位的全部座位（扁平成单层数组）
 * 用于座位查找和互斥检查
 * @returns {Array} 所有座位对象的数组
 */
function getAllSeats() {
  const seats = []
  firstClass.value.forEach(r => { seats.push(...r.left, ...r.right) })
  premiumRows.value.forEach(r => { seats.push(...r.left, ...r.right) })
  economyRows.value.forEach(r => { seats.push(...r.left, ...r.right) })
  return seats
}

/**
 * 核心选座逻辑：为当前乘机人选择座位
 *
 * 处理流程：
 * 1. 校验座位状态：已售或阻挡的座位不可选
 * 2. 校验乘机人互斥：已被其他乘机人选中的座位不可重复选择
 * 3. 清除当前乘机人的旧选座记录
 * 4. 如果该乘机人有关联儿童，也清除儿童的旧座位
 * 5. 为当前乘机人分配座位
 * 6. 如果有关联儿童，自动调用 autoAssignChildSeat 查找相邻座位
 * 7. 自动切换到下一个未选座的乘机人
 *
 * @param {object} seat - 被点击的座位对象
 */
function selectSeat(seat) {
  seatSubmitError.value = ''
  // 已售或阻挡的座位不可选
  if (seat.status === 'sold' || seat.blocked) {
    ElMessage.warning(t('该座位不可选'))
    return
  }
  // 检查是否被其他乘机人选中（座位互斥）
  const otherIndex = passengers.value.findIndex((p, i) =>
    i !== currentPassengerIndex.value && p.assignedSeatId === seat.id
  )
  if (otherIndex >= 0) {
    ElMessage.warning(t('该座位已被其他乘机人选择'))
    return
  }

  const p = passengers.value[currentPassengerIndex.value]

  // 如果该乘机人之前已选座，先清除旧选择
  if (p.assignedSeat) {
    // 如果有关联儿童，也清除儿童的旧座位（后续重新自动分配）
    if (p.linkedChild !== undefined) {
      const child = passengers.value[p.linkedChild]
      if (child) {
        child.assignedSeatId = null
        child.assignedSeat = ''
      }
    }
  }

  // 为当前乘机人分配新座位
  p.assignedSeatId = seat.id
  p.assignedSeat = `${seat.row}${seat.col}`
  console.log('[选座] 座位已选:', p.name, p.type, 'hasLinkedChild:', p.linkedChild)

  // 如果该乘机人有关联儿童，自动查找并分配相邻座位
  if (p.linkedChild !== undefined) {
    console.log('[选座] 尝试为儿童自动分配相邻座位...')
    autoAssignChildSeat(seat, p)
  }

  // 自动切换到下一个未选座的乘机人
  const next = passengers.value.findIndex((p, i) => i > currentPassengerIndex.value && !p.assignedSeat)
  if (next >= 0) {
    currentPassengerIndex.value = next
  }
}

/**
 * 自动为关联儿童分配相邻座位
 *
 * 查找规则：
 * 1. 清除儿童之前已选的座位（如果成人换座则重新分配）
 * 2. 在所有座位中查找满足以下条件的座位：
 *    - 状态为 available（可选）且未被阻挡
 *    - 未被其他乘机人选中
 *    - 与成人座位同排（row）、同侧（position）
 *    - 列字母相邻（ASCII 差值绝对值为 1）
 *
 * 找到相邻座位后自动分配，否则提示手动选座
 *
 * @param {object} adultSeat - 成人已选的座位对象
 * @param {object} adultPassenger - 成人乘机人数据
 */
function autoAssignChildSeat(adultSeat, adultPassenger) {
  const childIndex = adultPassenger.linkedChild
  const child = passengers.value[childIndex]
  console.log('[选座] autoAssignChild: adult=', adultPassenger.name, 'child=', child?.name, 'childIndex=', childIndex)
  if (!child) {
    console.log('[选座] 儿童不存在')
    return
  }

  // 清除儿童之前的选座（支持换座后重新分配）
  if (child.assignedSeat) {
    child.assignedSeatId = null
    child.assignedSeat = ''
  }

  // 在所有座位中查找相邻可用座位
  const allSeats = getAllSeats()
  const adjacent = allSeats.find(s => {
    // 跳过已售或阻挡的座位
    if (s.status === 'sold' || s.blocked) return false
    // 跳过已被其他乘机人选中的座位
    if (passengers.value.some((p, i) => i !== childIndex && p.assignedSeatId === s.id)) return false
    // 必须同排、同侧、相邻列（ASCII差值绝对值为1），避免跨过道匹配
    return s.row === adultSeat.row &&
      s.position === adultSeat.position &&
      Math.abs(s.col.charCodeAt(0) - adultSeat.col.charCodeAt(0)) === 1
  })

  if (adjacent) {
    child.assignedSeatId = adjacent.id
    child.assignedSeat = `${adjacent.row}${adjacent.col}`
    ElMessage.success(t('已自动为儿童分配相邻座位 {seat}', { seat: child.assignedSeat }))
  } else {
    ElMessage.warning(t('未找到相邻座位，请手动为儿童选座'))
  }
}

/**
 * 计算属性：是否所有乘机人都已选好座位
 * @returns {boolean} 全部已选时返回 true
 */
const allAssigned = computed(() => {
  return passengers.value.every(p => p.assignedSeat)
})

/**
 * 将乘机人类型标识转换为中文显示
 * @param {string} type - 类型标识
 * @returns {string} 中文标签
 */
function typeLabel(type) {
  const map = { adult: '成人', child: '儿童', infant: '婴儿' }
  return t(map[type] || type)
}

/**
 * 将舱位类型标识转换为中文显示
 * @param {string} cabin - 舱位类型标识
 * @returns {string} 中文标签
 */
function cabinLabel(cabin) {
  const map = { economy: '经济舱', premium: '超级经济舱', business: '商务舱' }
  return t(map[cabin] || cabin)
}

// ==================== 座位确认提交 ====================

/**
 * 确认座位选择并跳转支付
 *
 * 流程：
 * 1. 如果还没有订单ID（从预订页直接进入选座），先调用接口创建订单
 * 2. 调用 confirm-seats 接口提交所有乘机人的座位选择
 * 3. 成功提示后，清除表单缓存，跳转到支付页面
 *
 * 异常处理：捕获网络错误或业务异常，显示错误信息
 */
async function confirmSeats() {
  if (confirming.value || !passengers.value.length || !allAssigned.value || countdown.value <= 0) return
  confirming.value = true
  seatSubmitError.value = ''
  try {
    let currentOrderId = orderId.value
    // 还未创建订单时（从预订流程进入），先创建订单
    if (!currentOrderId && bookingData.value) {
      const res = await request.post('/orders/create', {
        flightId: bookingData.value.flightId,
        cabin: bookingData.value.cabin,
        passengers: bookingData.value.passengers,
        contact: bookingData.value.contact,
        totalPrice: bookingData.value.totalPrice
      })
      currentOrderId = res.data.orderId
      orderId.value = currentOrderId
    }

    // 提交所有乘机人的座位选择
    await request.post('/orders/confirm-seats', {
      orderId: currentOrderId,
      seats: passengers.value.map(p => ({
        passengerName: p.name,
        type: p.type,
        seatId: p.assignedSeatId,
        seatLabel: p.assignedSeat
      }))
    })
    ElMessage.success(t('座位确认成功，即将跳转到支付页面...'))
    // 清除表单缓存，避免预订页下次打开时恢复
    localStorage.removeItem(`booking_form_${flightId.value}`)
    router.push(`/payment/${currentOrderId}`)
  } catch (e) {
    seatSubmitError.value = e.message || '暂时无法确认座位，请重试。'
    if (flightId.value) {
      await loadSeatMap(flightId.value)
      if (!seatLoadError.value) {
        const available = new Set(getAllSeats().filter(seat => seat.status === 'available').map(seat => seat.id))
        passengers.value.forEach(passenger => {
          if (!available.has(passenger.assignedSeatId)) {
            passenger.assignedSeatId = null
            passenger.assignedSeat = ''
          }
        })
      }
    }
  } finally {
    confirming.value = false
  }
}
</script>

<style scoped>
.seat-page { padding-top: clamp(16px, 3vw, 36px); padding-bottom: 80px; }
.back-action { padding-inline: 0; min-height: 44px; color: var(--av-text, #667085); }
.seat-header { margin: 6px 0 24px; }
.seat-header h1 { color: var(--av-ink, #111827); font-size: clamp(25px, 4vw, 36px); }
.seat-header p { margin-top: 7px; color: var(--av-text, #667085); }
.seat-layout {
  --available-seat: #e6efff;
  --available-text: #274594;
  --available-edge: #bacdf6;
  --selected-seat: #6243c7;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(255px, .43fr);
  align-items: start;
  gap: clamp(14px, 3vw, 24px);
}
.seat-layout.premium { --available-seat: #dcf7fa; --available-text: #07545f; --available-edge: #95d6df; }
.seat-panel {
  padding: clamp(14px, 3vw, 24px);
  min-width: 0;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 20px);
  background: #fff;
}
.seat-panel h2 { color: var(--av-ink, #111827); font-size: 19px; }
.seat-card-head { display: flex; justify-content: space-between; flex-wrap: wrap; align-items: center; gap: 8px; }
.seat-timer {
  padding: 6px 10px;
  border-radius: 8px;
  background: #fff2dd;
  color: #87530d;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.passenger-tabs { margin-top: 16px; }
.passenger-tabs :deep(.el-radio-group) { gap: 6px; }
.passenger-tabs :deep(.el-radio-button__inner) {
  min-height: 44px;
  border: 1px solid var(--av-border, #e6eaf2) !important;
  border-radius: 8px !important;
  box-shadow: none !important;
  white-space: normal;
}
.passenger-tabs :deep(.is-active .el-radio-button__inner) { background: #eee8ff; color: #4a32a3; }
.legend { display: flex; flex-wrap: wrap; gap: 8px 14px; margin: 16px 0; }
.legend-item { display: inline-flex; align-items: center; gap: 6px; color: var(--av-text, #667085); font-size: 13px; }
.dot { width: 14px; height: 14px; border-radius: 4px; border: 1px solid var(--av-border, #e6eaf2); }
.dot.available { background: var(--available-seat); border-color: var(--available-edge); }
.dot.selected { background: var(--selected-seat); }
.dot.sold { background: #eef0f4; }
.dot.blocked { background: #fff; border-style: dashed; border-color: #6b7280; }
.airplane-body {
  max-width: 440px;
  max-height: min(62vh, 560px);
  overflow-y: auto;
  margin: 0 auto;
  padding: 12px clamp(5px, 2vw, 18px);
  border: 1px solid #d8e2f3;
  border-radius: 28px 28px 12px 12px;
  background: #f5f8fd;
}
.cockpit {
  text-align: center;
  font-size: 13px;
  color: var(--av-text, #667085);
  padding: 6px 0 12px;
  margin-bottom: 10px;
  border-bottom: 1px solid var(--av-border, #e6eaf2);
}
.seat-rows { display: grid; gap: 4px; }
.seat-row, .seat-group { display: flex; align-items: center; gap: 4px; }
.row-label { flex: 0 0 21px; text-align: center; font-size: 12px; color: var(--av-text, #667085); }
.seat-group { flex: 1; min-width: 0; justify-content: center; }
.aisle { flex: 0 0 clamp(8px, 4vw, 26px); }
.seat {
  flex: 0 1 44px;
  min-width: 0;
  height: 44px;
  border-radius: 7px;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
  border: 1px solid transparent;
}
.seat:focus-visible { outline: 2px solid var(--av-ink, #111827); outline-offset: 1px; }
.seat-available { background: var(--available-seat); border-color: var(--available-edge); color: var(--available-text); }
.seat-available:hover { border-color: var(--av-blue, #3867ff); }
.seat-sold { background: #eef0f4; color: #576176; text-decoration: line-through; }
.seat-blocked { background: #fff; color: #4b5563; border-color: #6b7280; border-style: dashed; }
.seat:disabled { cursor: not-allowed; }
.seat-selected { background: var(--selected-seat); color: #fff; border: 2px solid #25125e; font-weight: 700; }
.seat-empty { display: grid; gap: 10px; justify-items: center; padding: 24px 0; color: var(--av-text, #667085); }
.seat-summary { position: sticky; top: 84px; }
.seat-progress { margin: 8px 0 14px; color: var(--av-text, #667085); font-size: 14px; }
.assign-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-top: 1px solid var(--av-border, #e6eaf2);
  color: var(--av-ink, #111827);
}
.assign-row small { display: block; color: var(--av-text, #667085); }
.assign-row strong { color: #4a32a3; font-variant-numeric: tabular-nums; }
.unassigned, .seat-error { color: #895711; }
.seat-error { margin-top: 8px; font-size: 14px; }
.total-row strong { font-size: 20px; }
.seat-cta { width: 100%; margin: 12px 0 0; min-height: 46px; }
.seat-cta:not(:disabled) { background: var(--av-cta, #3867ff); border-color: transparent; }

@media (max-width: 790px) {
  .seat-layout { grid-template-columns: minmax(0, 1fr); }
  .seat-summary { position: static; }
  .airplane-body { max-height: min(48vh, 440px); }
}
@media (max-width: 540px) {
  .seat-page { padding-inline: 16px; }
  .seat-group, .seat-row { gap: 3px; }
  .row-label { flex-basis: 16px; }
  .aisle { flex-basis: 10px; }
}
</style>
