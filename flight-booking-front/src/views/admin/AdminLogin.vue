<template>
  <!-- 管理后台登录页面：深色渐变背景 + 居中白色登录卡片 -->
  <div class="admin-login-page">
    <div class="login-box">
      <div class="login-language"><LanguageSwitch /></div>
      <!-- 页面标题：飞机图标 + "管理后台" -->
      <h2>{{ t('✈ 管理后台') }}</h2>

      <!-- 登录表单：包含用户名和密码两个字段 -->
      <!-- formRef 用于表单校验，@submit.prevent 阻止表单默认提交行为 -->
      <el-form :model="form" :rules="rules" :validate-on-rule-change="false" ref="formRef" label-width="80px" @submit.prevent="handleLogin">
        <!-- 用户名输入框 -->
        <el-form-item :label="t('用户名')" prop="username">
          <el-input v-model="form.username" :placeholder="t('请输入管理员账号')" />
        </el-form-item>

        <!-- 密码输入框：show-password 支持切换明文/密文显示 -->
        <el-form-item :label="t('密码')" prop="password">
          <el-input v-model="form.password" type="password" :placeholder="t('请输入密码')" show-password />
        </el-form-item>

        <!-- 登录按钮：宽度撑满，加载时显示 loading 动画 -->
        <el-form-item>
          <el-button type="primary" @click="handleLogin" :loading="loading" style="width: 100%">
            {{ t('登录') }}
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 提示文字：Mock 模式下使用固定账号密码 -->
      <p class="tip">{{ t('提示：输入用户名 admin 及密码 admin123（Mock模式）') }}</p>
    </div>
  </div>
</template>

<script setup>
import { useLocalizedValidation } from '@/utils/localizedValidation'
import { t } from '@/i18n'
import LanguageSwitch from '@/components/LanguageSwitch.vue'
/**
 * AdminLogin.vue - 管理后台登录页
 * ================================
 * 功能说明：
 * 1. 提供管理员登录界面，包含用户名和密码输入
 * 2. 表单校验：用户名和密码均为必填项
 * 3. 调用 userStore.login 进行登录认证
 * 4. 登录成功后校验是否为管理员账号，是则跳转仪表盘，否则登出并提示
 * 5. Mock 模式下使用固定账号 admin / admin123 进行测试
 */

import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'

/** Vue Router 实例，用于登录成功后跳转 */
const router = useRouter()
/** Pinia 用户状态管理 Store，用于登录/登出操作 */
const userStore = useUserStore()

/** 表单组件引用，用于触发表单校验方法 */
const formRef = ref(null)
useLocalizedValidation(formRef)

/** 登录按钮的 loading 状态，防止重复提交 */
const loading = ref(false)

/**
 * 登录表单数据（响应式对象）
 * 使用 reactive 而非 ref 是因为表单字段适合作为一个整体管理
 */
const form = reactive({ username: '', password: '' })

/**
 * 表单校验规则
 * 用户名和密码均为必填项，失焦时触发校验
 */
const rules = computed(() => ({
  username: [{ required: true, message: t('请输入用户名'), trigger: 'blur' }],
  password: [{ required: true, message: t('请输入密码'), trigger: 'blur' }]
}))

/**
 * 处理登录表单提交
 * 流程：
 * 1. 触发表单校验，校验不通过则直接返回
 * 2. 调用 userStore.login 执行登录请求
 * 3. 检查返回的用户身份是否为管理员
 * 4. 管理员 → 跳转仪表盘；非管理员 → 登出并提示
 * @async
 */
async function handleLogin() {
  // 触发表单校验，validate() 返回 Promise，校验失败时 catch 返回 false
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    // 调用 Pinia Store 中的登录方法，传入用户名和密码
    await userStore.login(form.username, form.password)
    // 登录后检查用户角色：只有管理员可以进入后台
    if (userStore.isAdmin) {
      ElMessage.success(t('管理员登录成功'))
      router.push('/admin/dashboard')
    } else {
      // 非管理员账号：提示并登出，防止意外进入后台
      ElMessage.warning(t('非管理员账号，请使用管理员账号登录'))
      userStore.logout()
    }
  } catch (e) {
    ElMessage.error(t('登录失败'))
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
/* 全屏登录页：深蓝渐变背景，内容居中 */
.admin-login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%);
}
/* 登录卡片：白色圆角卡片，带阴影 */
.login-box {
  width: min(400px, calc(100% - 24px));
  padding: 40px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.3);
}
.login-language { display: flex; justify-content: flex-end; margin-bottom: 12px; }
/* 登录标题 */
.login-box h2 {
  text-align: center;
  margin-bottom: 30px;
  font-size: 24px;
}
/* 底部提示文字 */
.tip {
  text-align: center;
  color: #909399;
  font-size: 12px;
  margin-top: 16px;
}
</style>
