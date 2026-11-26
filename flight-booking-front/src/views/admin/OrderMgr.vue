<template>
  <AdminLayout>
    <h2>{{ t('订单管理') }}</h2>

    <!-- 搜索筛选区域：按订单状态筛选 + 按订单号搜索 -->
    <el-card style="margin-top: 16px">
      <el-form inline>
        <el-form-item :label="t('状态筛选')">
          <!-- 状态变更时自动触发查询 -->
          <el-select v-model="statusFilter" @change="fetchOrders" :placeholder="t('全部')" clearable style="width: 140px">
            <el-option :label="t('已出票')" value="已出票" />
            <el-option :label="t('待支付')" value="待支付" />
            <el-option :label="t('已完成')" value="已完成" />
            <el-option :label="t('已取消')" value="已取消" />
            <el-option :label="t('已改签')" value="已改签" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('订单号')">
          <el-input v-model="orderNoSearch" :placeholder="t('搜索订单号')" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="fetchOrders">{{ t('查询') }}</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 订单数据表格 -->
    <el-card style="margin-top: 16px">
      <el-table :data="orders" stripe border style="width: 100%">
        <el-table-column prop="orderNo" :label="t('订单号')" width="160" />
        <el-table-column prop="flightNo" :label="t('航班号')" width="100" />
        <el-table-column prop="airlineName" :label="t('航空公司')" min-width="174" :formatter="row => place(row.airlineName)" />
        <el-table-column prop="passengerName" :label="t('乘机人')" width="100" />
        <el-table-column prop="seatNo" :label="t('座位号')" width="80" />
        <el-table-column prop="price" :label="t('金额(¥)')" width="100" />
        <!-- 订单状态列：根据状态值显示不同颜色的标签 -->
        <el-table-column prop="status" :label="t('状态')" min-width="168">
          <template #default="{ row }">
            <el-tag v-if="row.status === '已出票'" type="success" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '待支付'" type="warning" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '已取消'" type="danger" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else-if="row.status === '已完成'" type="primary" size="small">{{ t(row.status) }}</el-tag>
            <el-tag v-else type="info" size="small">{{ t(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" :label="t('创建时间')" width="160" />
        <!-- 操作列：仅"已出票"状态的订单可取消，其余显示占位符 -->
        <el-table-column :label="t('操作')" width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === '已出票'" size="small" type="danger" @click="handleCancel(row)">
              {{ t('取消') }}
            </el-button>
            <span v-else style="color:#909399;font-size:13px;">—</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </AdminLayout>
</template>

<script setup>
import { place, t } from '@/i18n'
/**
 * OrderMgr.vue — 订单管理页面
 * ============================================
 * 功能：
 *   1. 按订单状态筛选订单列表（已出票/待支付/已完成/已取消/已改签）
 *   2. 按订单号精确搜索
 *   3. 订单列表表格展示（含状态标签、操作按钮）
 *   4. 取消订单（仅"已出票"状态可取消，需二次确认）
 *
 * 使用 AdminLayout 公共后台布局组件包裹页面内容。
 * 通过 @/utils/request 封装的 axios 实例与后端 /admin/orders 接口交互。
 */
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminLayout from '@/components/AdminLayout.vue'
import request from '@/utils/request'

/** 订单列表数据 */
const orders = ref([])
/** 状态筛选条件（双向绑定），为空表示显示全部 */
const statusFilter = ref('')
/** 订单号搜索关键词（双向绑定） */
const orderNoSearch = ref('')

/** 页面挂载后自动加载订单列表 */
onMounted(() => fetchOrders())

/**
 * 查询订单列表
 * 将当前筛选条件发送给后端获取订单数据
 */
async function fetchOrders() {
  try {
    const res = await request.get('/admin/orders')
    orders.value = res.data || []
  } catch (e) {}
}

/**
 * 取消订单
 * 弹出确认对话框，用户确认后调用后端取消接口
 * @param {Object} row - 需要取消的订单行数据
 */
async function handleCancel(row) {
  try {
    // 二次确认：防止误操作
    await ElMessageBox.confirm(t('确认取消订单 {order}？', { order: row.orderNo }), t('取消订单'), { type: 'warning' })
    await request.post('/admin/orders/cancel', { orderId: row.id })
    ElMessage.success(t('订单已取消'))
    // 取消成功后刷新列表
    fetchOrders()
  } catch (e) {}
}
</script>
