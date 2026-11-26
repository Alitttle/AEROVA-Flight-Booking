<template>
  <div>
    <!-- 顶部导航栏 -->
    <NavBar />
    <!-- 页面主体容器 -->
    <div class="page-container">
      <!-- 登录表单容器：限定宽度并居中显示 -->
      <div class="login-box">
        <h2>{{ t('用户登录') }}</h2>
        <!-- 登录表单：绑定 form 数据模型与 rules 校验规则 -->
        <el-form :model="form" :rules="rules" ref="formRef" label-position="top" :validate-on-rule-change="false" @submit.prevent="handleLogin">
          <!-- 用户名输入 -->
          <el-form-item :label="t('用户名')" prop="username">
            <el-input v-model="form.username" :placeholder="t('请输入用户名')" autocomplete="username" />
          </el-form-item>
          <!-- 密码输入：带显示/隐藏切换 -->
          <el-form-item :label="t('密码')" prop="password">
            <el-input v-model="form.password" type="password" :placeholder="t('请输入密码')" autocomplete="current-password" show-password />
          </el-form-item>
          <!-- 操作按钮区 -->
          <el-form-item>
            <!-- 登录按钮：点击触发登录逻辑，loading 态防重复提交 -->
            <el-button type="primary" native-type="submit" :loading="loading">{{ t('登录') }}</el-button>
            <!-- 跳转至注册页面 -->
            <el-button @click="$router.push({ name: 'Register', query: route.query })">{{ t('去注册') }}</el-button>
          </el-form-item>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useLocalizedValidation } from '@/utils/localizedValidation'
import { t } from '@/i18n'
/**
 * LoginView - 用户登录组件
 *
 * 功能描述：
 *   提供系统登录界面，支持用户名+密码的登录方式。
 *   集成表单校验，登录成功后根据用户角色（普通用户/管理员）
 *   自动跳转到对应页面。登录状态通过 userStore Pinia 状态库管理。
 */

import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import NavBar from '@/components/NavBar.vue'

/** Vue Router 实例，用于登录后的页面跳转 */
const router = useRouter()
const route = useRoute()
/** 用户状态管理 Pinia Store，封装登录/登出/注册等操作 */
const userStore = useUserStore()
/** 表单组件引用，用于手动触发表单校验 */
const formRef = ref(null)
useLocalizedValidation(formRef)
/** 登录提交按钮的加载态，防止重复提交 */
const loading = ref(false)

/**
 * 登录表单数据模型（双向绑定）
 * @property {string} username - 用户名
 * @property {string} password - 密码
 */
const form = reactive({
  username: '',
  password: ''
})

/**
 * 登录表单校验规则
 * - username：必填，失焦时触发校验
 * - password：必填，失焦时触发校验
 */
const rules = computed(() => ({
  username: [{ required: true, message: t('请输入用户名'), trigger: 'blur' }],
  password: [{ required: true, message: t('请输入密码'), trigger: 'blur' }]
}))

/**
 * 处理登录提交
 * 执行流程：
 *   1. 触发表单前端校验，校验不通过则中止
 *   2. 调用 userStore.login() 发送登录请求
 *   3. 登录成功后，管理员跳转后台管理页，普通用户跳转首页
 *   4. 登录失败时展示后端返回的错误信息
 */
async function handleLogin() {
  if (loading.value) return
  // 前端表单校验：校验失败直接返回
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  // 开启按钮加载态
  loading.value = true
  try {
    // 调用 Pinia Store 中的登录方法
    await userStore.login(form.username, form.password)
    ElMessage.success(t('登录成功'))

    // 根据用户角色分流跳转
    if (userStore.isAdmin) {
      router.push('/admin/dashboard') // 管理员：跳转后台首页
    } else {
      const redirect = route.query.redirect
      const target = typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//')
        ? router.resolve(redirect)
        : null
      if (target?.name && target.meta.requiresAuth && !target.meta.requiresAdmin) {
        router.replace({ name: target.name, params: target.params, query: target.query })
      } else {
        router.replace('/')
      }
    }
  } catch {
    // Request errors are displayed by the shared interceptor.
  } finally {
    // 无论成功失败，恢复按钮可用状态
    loading.value = false
  }
}
</script>

<style scoped>
/* 登录表单容器：限制最大宽度并水平居中，上方留出间距 */
.login-box {
  max-width: 400px;
  margin: 60px auto;
}

/* 登录标题：居中加粗显示 */
.login-box h2 {
  text-align: center;
  margin-bottom: 30px;
  font-size: 24px;
}
</style>
