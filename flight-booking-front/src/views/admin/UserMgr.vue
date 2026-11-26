<template>
  <AdminLayout>
    <h2>{{ t('用户管理') }}</h2>

    <!-- 搜索筛选区域：按用户名搜索 -->
    <el-card style="margin-top: 16px">
      <el-form inline>
        <el-form-item :label="t('用户名')">
          <el-input v-model="usernameSearch" :placeholder="t('搜索用户名')" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="fetchUsers">{{ t('查询') }}</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 用户数据表格 -->
    <el-card style="margin-top: 16px">
      <el-table :data="users" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="username" :label="t('用户名')" width="120" />
        <el-table-column prop="phone" :label="t('手机号')" width="140" />
        <!-- 角色列：管理员显示红色标签，普通用户显示灰色标签 -->
        <el-table-column prop="role" :label="t('角色')" min-width="126">
          <template #default="{ row }">
            <el-tag v-if="row.role === 'admin'" type="danger" size="small">{{ t('管理员') }}</el-tag>
            <el-tag v-else type="info" size="small">{{ t('普通用户') }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="email" :label="t('邮箱')" width="200" />
        <el-table-column prop="createTime" :label="t('注册时间')" width="160" />
        <el-table-column prop="orderCount" :label="t('订单数')" width="80" />
        <!-- 用户状态列：正常（绿色）或禁用（红色） -->
        <el-table-column :label="t('状态')" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'active'" type="success" size="small">{{ t('账户正常') }}</el-tag>
            <el-tag v-else type="danger" size="small">{{ t('禁用') }}</el-tag>
          </template>
        </el-table-column>
        <!-- 操作列：切换启用/禁用状态 -->
        <el-table-column :label="t('操作')" width="120" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="toggleStatus(row)">
              {{ t(row.status === 'active' ? '禁用用户' : '启用用户') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </AdminLayout>
</template>

<script setup>
import { t } from '@/i18n'
/**
 * UserMgr.vue — 用户管理页面
 * ============================================
 * 功能：
 *   1. 按用户名搜索用户列表
 *   2. 用户列表表格展示（含角色标签、状态标签、操作按钮）
 *   3. 切换用户启用/禁用状态（前端直接切换，不调用后端）
 *
 * 使用 AdminLayout 公共后台布局组件包裹页面内容。
 * 通过 @/utils/request 封装的 axios 实例与后端 /admin/users 接口交互。
 * 当后端接口不可用时，使用 Mock 回退数据填充列表。
 */
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import AdminLayout from '@/components/AdminLayout.vue'
import request from '@/utils/request'

/** 用户列表数据 */
const users = ref([])
/** 用户名搜索关键词（双向绑定） */
const usernameSearch = ref('')

/** 页面挂载后自动加载用户列表 */
onMounted(() => fetchUsers())

/**
 * 查询用户列表
 * 尝试从后端获取数据，失败时使用 Mock 回退数据
 */
async function fetchUsers() {
  try {
    const res = await request.get('/admin/users')
    users.value = res.data || []
  } catch (e) {
    // 后端请求失败时，使用 Mock 回退数据保证页面可展示
    // 生成 8 个模拟用户：第一个为管理员，其余为普通用户，最后一个为禁用状态
    users.value = Array.from({ length: 8 }, (_, i) => ({
      id: i + 1,
      username: ['admin', 'zhangsan', 'lisi', 'wangwu', 'zhaoliu', 'sunqi', 'zhouba', 'wujiu'][i],
      phone: `1380000${String(i).padStart(4, '0')}`,
      role: i === 0 ? 'admin' : 'user',
      email: `user${i}@example.com`,
      createTime: '2026-0' + Math.ceil((i + 1) / 3) + '-0' + ((i % 3) + 1),
      orderCount: i === 0 ? 0 : Math.floor(Math.random() * 20) + 1,
      status: i < 7 ? 'active' : 'disabled'
    }))
  }
}

/**
 * 切换用户启用/禁用状态
 * 直接在前端修改行数据状态并给出提示，不调用后端接口
 * @param {Object} row - 当前用户行数据
 */
async function toggleStatus(row) {
  // 状态取反：active <-> disabled
  row.status = row.status === 'active' ? 'disabled' : 'active'
  ElMessage.success(t(row.status === 'active' ? '已启用用户 {name}' : '已禁用用户 {name}', { name: row.username }))
}
</script>
