<template>
  <div>
    <!-- 顶部导航栏 -->
    <NavBar />
    <!-- 页面主体容器 -->
    <div class="page-container">
      <!-- 注册表单容器：限定宽度并居中显示 -->
      <div class="register-box">
        <h2>{{ t('用户注册') }}</h2>
        <!-- 注册表单：绑定 form 数据模型与 rules 校验规则 -->
        <el-form :model="form" :rules="rules" ref="formRef" label-position="top" :validate-on-rule-change="false">
          <!-- 用户名输入 -->
          <el-form-item :label="t('用户名')" prop="username">
            <el-input v-model="form.username" :placeholder="t('请输入用户名')" />
          </el-form-item>
          <!-- 密码输入：带显示/隐藏切换 -->
          <el-form-item :label="t('密码')" prop="password">
            <el-input v-model="form.password" type="password" :placeholder="t('请输入密码')" show-password />
          </el-form-item>
          <!-- 确认密码：与密码字段进行一致性校验 -->
          <el-form-item :label="t('确认密码')" prop="confirmPassword">
            <el-input v-model="form.confirmPassword" type="password" :placeholder="t('请再次输入密码')" show-password />
          </el-form-item>
          <!-- 手机号输入 -->
          <el-form-item :label="t('手机号')" prop="phone">
            <el-input v-model="form.phone" :placeholder="t('请输入手机号')" />
          </el-form-item>
          <!-- 操作按钮区 -->
          <el-form-item>
            <!-- 注册按钮：点击触发注册逻辑，loading 态防重复提交 -->
            <el-button type="primary" @click="handleRegister" :loading="loading">{{ t('注册') }}</el-button>
            <!-- 跳转至登录页面 -->
            <el-button @click="goToLogin">{{ t('已有账号？去登录') }}</el-button>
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
 * RegisterView - 用户注册组件
 *
 * 功能描述：
 *   提供新用户注册功能，需要填写用户名、密码、确认密码和手机号。
 *   集成了多项前端表单校验：密码长度、两次密码一致性、手机号格式。
 *   注册成功后自动跳转至登录页面。
 */

import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import NavBar from '@/components/NavBar.vue'

/** Vue Router 实例，用于注册成功后的页面跳转 */
const router = useRouter()
const route = useRoute()

function goToLogin() {
  router.replace({ name: 'Login', query: route.query })
}
/** 用户状态管理 Pinia Store，封装注册等操作 */
const userStore = useUserStore()
/** 表单组件引用，用于手动触发表单校验 */
const formRef = ref(null)
useLocalizedValidation(formRef)
/** 注册按钮的加载态，防止重复提交 */
const loading = ref(false)

/**
 * 注册表单数据模型（双向绑定）
 * @property {string} username - 用户名
 * @property {string} password - 密码
 * @property {string} confirmPassword - 确认密码，需与 password 一致
 * @property {string} phone - 手机号
 */
const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  phone: ''
})

/**
 * 自定义校验函数：确认密码是否与密码一致
 * Element Plus 自定义校验器，接收 rule/value/callback 三个参数
 *
 * @param {object} rule - 校验规则对象（Element Plus 传入）
 * @param {string} value - 当前字段值（确认密码）
 * @param {function} callback - 校验完成回调，无参数表示通过，传入 Error 表示失败
 */
const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) {
    callback(new Error(t('两次输入的密码不一致')))
  } else {
    callback()
  }
}

/**
 * 注册表单校验规则
 * - username：必填，失焦时触发
 * - password：必填 + 最小长度 6 位
 * - confirmPassword：必填 + 自定义密码一致性校验
 * - phone：必填 + 正则匹配中国大陆手机号格式（1 开头，第二位 3-9，共 11 位）
 */
const rules = computed(() => ({
  username: [{ required: true, message: t('请输入用户名'), trigger: 'blur' }],
  password: [
    { required: true, message: t('请输入密码'), trigger: 'blur' },
    { min: 6, message: t('密码长度不能少于6位'), trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: t('请确认密码'), trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ],
  phone: [
    { required: true, message: t('请输入手机号'), trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: t('请输入正确的手机号'), trigger: 'blur' }
  ]
}))

/**
 * 处理注册提交
 * 执行流程：
 *   1. 触发表单前端校验（含密码一致性、手机号格式等），校验不通过则中止
 *   2. 调用 userStore.register() 发送注册请求
 *   3. 注册成功后提示用户并跳转至登录页面
 *   4. 注册失败时展示后端返回的错误信息
 */
async function handleRegister() {
  // 前端表单校验：校验失败直接返回
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  // 开启按钮加载态，防重复提交
  loading.value = true
  try {
    // 调用 Pinia Store 中的注册方法
    await userStore.register(form.username, form.password, form.phone)
    ElMessage.success(t('注册成功，请登录'))
    // 注册成功跳转至登录页面
    goToLogin()
  } catch {
    // Request errors are displayed by the shared interceptor.
  } finally {
    // 无论成功失败，恢复按钮可用状态
    loading.value = false
  }
}
</script>

<style scoped>
/* 注册表单容器：限制最大宽度并水平居中，上方留出间距 */
.register-box {
  max-width: 400px;
  margin: 40px auto;
}

/* 注册标题：居中加粗显示 */
.register-box h2 {
  text-align: center;
  margin-bottom: 30px;
  font-size: 24px;
}
</style>
