<template>
  <AdminLayout>
    <!-- 页面头部：标题 + 新增航班按钮 -->
    <div class="page-header">
      <h2>{{ t('航班管理') }}</h2>
      <el-button type="primary" @click="openAdd">
        <el-icon><Plus /></el-icon> {{ t('新增航班') }}
      </el-button>
    </div>

    <!-- 搜索筛选区域：支持按航班号、出发城市、到达城市筛选 -->
    <el-card style="margin-top: 16px">
      <el-form inline>
        <el-form-item :label="t('航班号')">
          <el-input v-model="search.flightNo" :placeholder="t('搜索航班号')" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item :label="t('出发城市')">
          <el-select v-model="search.departure" :placeholder="t('全部')" clearable style="width: 140px">
            <el-option v-for="c in cities" :key="c" :label="place(c)" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('到达城市')">
          <el-select v-model="search.destination" :placeholder="t('全部')" clearable style="width: 140px">
            <el-option v-for="c in cities" :key="c" :label="place(c)" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="fetchFlights">{{ t('查询') }}</el-button>
          <el-button @click="resetSearch">{{ t('重置') }}</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 航班数据表格：展示航班列表，包含航班号、航司、起降地、时间、票价、余座、状态等字段 -->
    <el-card style="margin-top: 16px">
      <el-table :data="flights" stripe border style="width: 100%">
        <el-table-column prop="flightNo" :label="t('航班号')" width="100" />
        <el-table-column prop="airlineName" :label="t('航空公司')" min-width="174" :formatter="row => place(row.airlineName)" />
        <el-table-column prop="departure" :label="t('出发地')" min-width="110" :formatter="row => place(row.departure)" />
        <el-table-column prop="destination" :label="t('目的地')" min-width="110" :formatter="row => place(row.destination)" />
        <el-table-column prop="departureTime" :label="t('出发时间')" width="160" />
        <el-table-column prop="arrivalTime" :label="t('到达时间')" width="160" />
        <el-table-column prop="price" :label="t('票价(¥)')" width="90" />
        <el-table-column prop="seatsAvailable" :label="t('余座')" width="60" />
        <!-- 状态列：根据航班状态显示不同颜色的标签 -->
        <el-table-column prop="status" :label="t('状态')" min-width="106">
          <template #default="{ row }">
            <el-tag v-if="row.status === '准点'" type="success" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '延误'" type="warning" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else type="danger" size="small">{{ t(row.status === '取消' ? '已取消' : row.status) }}</el-tag>
          </template>
        </el-table-column>
        <!-- 操作列：编辑和下架按钮，已完成的航班不允许编辑 -->
        <el-table-column :label="t('操作')" width="160" fixed="right">
          <template #default="{ row }">
            <el-button size="small" :disabled="row.status === '已完成'" @click="openEdit(row)">{{ t('编辑') }}</el-button>
            <el-button size="small" type="danger" @click="handleOffline(row)">{{ t('下架') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑航班对话框：双向绑定，根据 editing 状态切换标题 -->
    <el-dialog v-model="dialogVisible" :title="t(editing ? '编辑航班' : '新增航班')" width="min(600px, 94vw)">
      <el-form :model="form" :rules="rules" :validate-on-rule-change="false" ref="formRef" label-width="100px">
        <!-- 第一行：航班号 + 航空公司 -->
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item :label="t('航班号')" prop="flightNo">
              <el-input v-model="form.flightNo" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item :label="t('航空公司')" prop="airlineName">
              <el-select v-model="form.airlineName" style="width: 100%">
                <el-option v-for="a in airlines" :key="a" :label="place(a)" :value="a" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <!-- 第二行：出发地 + 目的地 -->
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item :label="t('出发地')" prop="departure">
              <el-select v-model="form.departure" style="width: 100%">
                <el-option v-for="c in cities" :key="c" :label="place(c)" :value="c" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item :label="t('目的地')" prop="destination">
              <el-select v-model="form.destination" style="width: 100%">
                <el-option v-for="c in cities" :key="c" :label="place(c)" :value="c" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <!-- 第三行：出发时间 + 到达时间（日期时间选择器） -->
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item :label="t('出发时间')" prop="departureTime">
              <el-date-picker v-model="form.departureTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item :label="t('到达时间')" prop="arrivalTime">
              <el-date-picker v-model="form.arrivalTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <!-- 第四行：票价 + 座位数 + 状态 -->
        <el-row :gutter="16">
          <el-col :xs="24" :sm="8">
            <el-form-item :label="t('票价')" prop="price">
              <el-input v-model.number="form.price" type="number" :min="0" :placeholder="t('票价')" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item :label="t('座位数')" prop="seatsAvailable">
              <el-input v-model.number="form.seatsAvailable" type="number" :min="0" :max="300" :placeholder="t('座位数')" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item :label="t('状态')" prop="status">
              <el-select v-model="form.status" style="width: 100%">
                <el-option :label="t('准点')" value="准点" />
                <el-option :label="t('延误')" value="延误" />
                <el-option :label="t('已取消')" value="取消" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <!-- 对话框底部操作按钮 -->
      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('取消') }}</el-button>
        <el-button type="primary" @click="handleSave" :loading="saving">{{ t('保存') }}</el-button>
      </template>
    </el-dialog>
  </AdminLayout>
</template>

<script setup>
import { useLocalizedValidation } from '@/utils/localizedValidation'
import { place, t } from '@/i18n'
/**
 * FlightMgr.vue — 航班管理页面
 * ============================================
 * 功能：
 *   1. 航班搜索与筛选（按航班号、出发城市、到达城市）
 *   2. 航班列表表格展示（含状态标签、操作按钮）
 *   3. 新增航班对话框（表单校验 + 提交保存）
 *   4. 编辑航班信息对话框
 *   5. 下架航班（二次确认后提交）
 *
 * 使用 AdminLayout 公共后台布局组件包裹页面内容。
 * 通过 @/utils/request 封装的 axios 实例与后端 /flights/query 和 /admin/flights/* 接口交互。
 */
import { computed, ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import AdminLayout from '@/components/AdminLayout.vue'
import request from '@/utils/request'

/** 可选城市列表，用于出发地和目的地下拉选择 */
const defaultCities = ['北京', '上海', '广州', '深圳', '成都', '杭州', '武汉', '西安', '南京', '重庆']
/** 可选航空公司列表，用于表单中的航司下拉选择 */
const defaultAirlines = ['中国国际航空', '东方航空', '南方航空', '海南航空', '春秋航空', '吉祥航空', '四川航空', '厦门航空']

/** 当前展示的航班列表数据 */
const flights = ref([])
/** 搜索条件：航班号、出发城市、到达城市（双向绑定） */
const search = reactive({ flightNo: '', departure: '', destination: '' })
const cities = computed(() => {
  const routeCities = flights.value.flatMap(flight => [flight.departure, flight.destination])
  routeCities.push(search.departure, search.destination)
  return [...new Set([...defaultCities, ...routeCities.filter(Boolean)])]
})
const airlines = computed(() => {
  const flightAirlines = flights.value.map(flight => flight.airlineName)
  return [...new Set([...defaultAirlines, ...flightAirlines.filter(Boolean)])]
})
/** 控制新增/编辑对话框的显示与隐藏 */
const dialogVisible = ref(false)
/** 标记当前是否处于编辑模式（true: 编辑, false: 新增） */
const editing = ref(false)
/** 保存按钮的加载状态，防止重复提交 */
const saving = ref(false)
/** 表单组件引用，用于触发 validate() 方法 */
const formRef = ref(null)
useLocalizedValidation(formRef)


/**
 * 航班表单数据模型
 * - id: 编辑时存储航班ID，新增时为 null
 * - isDirect/aircraft/baggageAllowance: 固定默认值，不与空态表单一起重置
 */
const form = reactive({
  id: null,
  flightNo: '',
  airlineName: '',
  departure: '',
  destination: '',
  departureTime: '',
  arrivalTime: '',
  price: 0,
  seatsAvailable: 100,
  status: '准点',
  isDirect: 1,
  aircraft: 'Boeing 737-800',
  baggageAllowance: '20kg'
})

/**
 * 表单校验规则
 * - 必填校验：航班号、航司、出发地、目的地、出发/到达时间、票价、座位数
 * - 自定义校验：到达时间必须晚于出发时间
 */
const rules = computed(() => ({
  flightNo: [{ required: true, message: t('请输入航班号') }],
  airlineName: [{ required: true, message: t('请选择航空公司') }],
  departure: [{ required: true, message: t('请选择出发地') }],
  destination: [{ required: true, message: t('请选择目的地') }],
  departureTime: [{ required: true, message: t('请选择出发时间') }],
  arrivalTime: [
    { required: true, message: t('请选择到达时间') },
    {
      /**
       * 自定义校验器：验证到达时间必须严格大于出发时间
       */
      validator: (_rule, value, callback) => {
        if (value && form.departureTime && value <= form.departureTime) {
          callback(new Error(t('到达时间必须在出发时间之后')))
        } else {
          callback()
        }
      },
      trigger: 'change'
    }
  ],
  price: [{ required: true, message: t('请输入票价') }],
  seatsAvailable: [{ required: true, message: t('请输入座位数') }]
}))

/** 页面挂载后自动加载航班列表 */
onMounted(() => fetchFlights())

/**
 * 查询航班列表
 * 将当前搜索条件 + admin=true 标记发送给后端，获取管理端完整航班数据
 */
async function fetchFlights() {
  try {
    const res = await request.post('/flights/query', { ...search, admin: true })
    flights.value = res.data?.flights || []
  } catch (e) {}
}

/**
 * 重置搜索条件并重新查询
 * 清空所有筛选项，恢复到默认全量查询状态
 */
function resetSearch() {
  search.flightNo = ''
  search.departure = ''
  search.destination = ''
  fetchFlights()
}

/**
 * 打开新增航班对话框
 * 重置表单为初始默认值，标记为非编辑模式
 */
function openAdd() {
  editing.value = false
  // 使用 Object.assign 批量重置表单字段为默认值
  Object.assign(form, {
    id: null, flightNo: '', airlineName: '', departure: '', destination: '',
    departureTime: '', arrivalTime: '', price: 0, seatsAvailable: 100, status: '准点'
  })
  dialogVisible.value = true
}

/**
 * 打开编辑航班对话框
 * 将当前行数据填充到表单中，标记为编辑模式
 * @param {Object} row - 当前航班行数据
 */
function openEdit(row) {
  editing.value = true
  // 将整行数据覆盖到表单，保留未被 row 覆盖的固定字段（如 isDirect）
  Object.assign(form, row)
  dialogVisible.value = true
}

/**
 * 保存航班（新增或更新）
 * 先进行表单校验，校验通过后调用后端保存接口
 */
async function handleSave() {
  // 触发表单校验，失败则中止
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await request.post('/admin/flights/save', form)
    ElMessage.success(t(editing.value ? '更新成功' : '新增成功'))
    dialogVisible.value = false
    // 保存成功后刷新列表
    fetchFlights()
  } catch (e) {
    ElMessage.error(t('操作失败'))
  } finally {
    saving.value = false
  }
}

/**
 * 下架航班
 * 弹出确认对话框，用户确认后调用后端下架接口
 * @param {Object} row - 需要下架的航班行数据
 */
async function handleOffline(row) {
  try {
    // 二次确认：防止误操作
    await ElMessageBox.confirm(t('确认下架航班 {flight}？', { flight: row.flightNo }), t('确认下架'), { type: 'warning' })
    await request.post('/admin/flights/offline', { id: row.id })
    ElMessage.success(t('已下架'))
    // 下架成功后刷新列表
    fetchFlights()
  } catch (e) {}
}
</script>

<style scoped>
/* 页面头部布局：标题在左，操作按钮在右 */
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
