<template>
  <NavBar />
  <main class="page-container profile-page">
    <header class="profile-header">
      <h1>{{ t('个人资料') }}</h1>
      <p>{{ t('管理与你的预订关联的联系方式。') }}</p>
    </header>

    <div class="profile-layout">
      <nav class="account-menu" :aria-label="t('账户导航')">
        <RouterLink :to="{ name: 'UserProfile' }"><User aria-hidden="true" />{{ t('个人信息') }}</RouterLink>
        <RouterLink to="/my-orders"><Tickets aria-hidden="true" />{{ t('我的行程') }}</RouterLink>
      </nav>

      <section class="profile-card" aria-labelledby="personal-info">
        <h2 id="personal-info">{{ t('个人信息') }}</h2>
        <el-skeleton v-if="loading" :rows="3" class="profile-feedback" />
        <div v-else-if="loadError" class="profile-feedback">
          <p role="alert">{{ t('个人资料加载失败，请重试。') }}</p>
          <el-button @click="loadProfile">{{ t('重新加载') }}</el-button>
        </div>
        <form v-else class="profile-form" novalidate @submit.prevent="saveProfile">
          <div class="profile-field">
            <label for="profile-username">{{ t('用户名') }}</label>
            <input id="profile-username" :value="username" name="username" autocomplete="username" readonly />
          </div>
          <div class="profile-field">
            <label for="profile-phone">{{ t('手机号') }}</label>
            <input id="profile-phone" v-model.trim="phone" type="tel" name="phone" autocomplete="tel-national"
              :disabled="saving" :aria-invalid="Boolean(errors.phone)" :aria-describedby="errors.phone ? 'phone-error' : undefined"
              :placeholder="t('中国大陆 11 位手机号')" maxlength="11" inputmode="tel" @input="clearFeedback('phone')" />
            <p v-if="errors.phone" id="phone-error" class="field-error">{{ t(errors.phone) }}</p>
          </div>
          <div class="profile-field">
            <label for="profile-email">{{ t('邮箱') }}</label>
            <input id="profile-email" v-model.trim="email" type="email" name="email" autocomplete="email"
              :disabled="saving" :aria-invalid="Boolean(errors.email)" :aria-describedby="errors.email ? 'email-error' : undefined"
              maxlength="100" @input="clearFeedback('email')" />
            <p v-if="errors.email" id="email-error" class="field-error">{{ t(errors.email) }}</p>
          </div>

          <div class="profile-actions">
            <el-button native-type="submit" type="primary" :loading="saving" :disabled="!dirty || saving">{{ t('保存资料') }}</el-button>
            <button v-if="dirty" type="button" class="reset-button" :disabled="saving" @click="resetForm">{{ t('撤销更改') }}</button>
          </div>
          <p v-if="saveError" role="alert" class="field-error">{{ t(saveError) }}</p>
          <p v-if="saved" role="status" class="profile-saved">{{ t('个人资料已保存') }}</p>
        </form>
      </section>
    </div>
  </main>
</template>

<script setup>
import { t } from '@/i18n'
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { Tickets, User } from '@element-plus/icons-vue'
import NavBar from '@/components/NavBar.vue'
import request from '@/utils/request'

const username = ref('')
const phone = ref('')
const email = ref('')
const stored = ref({ phone: '', email: '' })
const errors = reactive({ phone: '', email: '' })
const loading = ref(true)
const loadError = ref(false)
const saving = ref(false)
const saved = ref(false)
const saveError = ref('')
const dirty = computed(() => phone.value !== stored.value.phone || email.value !== stored.value.email)

async function getProfile() {
  const { data } = await request.get('/user/info')
  if (!data?.username) throw new Error('未找到当前账户')
  return data
}

function useProfile(data) {
  username.value = data.username
  stored.value = { phone: data.phone || '', email: data.email || '' }
  resetForm()
}

async function loadProfile() {
  loading.value = true
  loadError.value = false
  try {
    useProfile(await getProfile())
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function clearFeedback(field) {
  errors[field] = ''
  saved.value = false
  saveError.value = ''
}

function resetForm() {
  phone.value = stored.value.phone
  email.value = stored.value.email
  clearFeedback('phone')
  clearFeedback('email')
}

async function saveProfile() {
  if (!dirty.value || saving.value) return
  errors.phone = phone.value && !/^1[3-9]\d{9}$/.test(phone.value) ? '请输入有效的 11 位手机号。' : ''
  errors.email = email.value && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.value) ? '请输入有效的邮箱地址。' : ''
  if (errors.phone || errors.email) {
    await nextTick()
    document.getElementById(errors.phone ? 'profile-phone' : 'profile-email')?.focus()
    return
  }

  saved.value = false
  saveError.value = ''
  saving.value = true
  const submitted = { phone: phone.value, email: email.value }
  try {
    await request.put('/user/info', submitted)
    const profile = await getProfile()
    if ((profile.phone || '') !== submitted.phone || (profile.email || '') !== submitted.email) {
      throw new Error('资料未持久化')
    }
    useProfile(profile)
    saved.value = true
  } catch {
    saveError.value = '暂时无法确认保存结果，请重试。'
  } finally {
    saving.value = false
  }
}

onMounted(loadProfile)
</script>

<style scoped>
.profile-page { max-width: 1080px; padding-top: clamp(28px, 5vw, 60px); color: var(--av-ink, #111827); }
.profile-header { margin-bottom: 24px; }
.profile-header h1 { font-size: clamp(28px, 4vw, 40px); line-height: 1.18; }
.profile-header p { margin-top: 8px; color: var(--av-text, #505d74); }
.profile-layout { display: grid; grid-template-columns: minmax(150px, 220px) minmax(0, 1fr); gap: 18px; align-items: start; }
.account-menu {
  display: grid;
  gap: 4px;
  padding: 8px;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 22px);
  background: rgba(255, 255, 255, .78);
  backdrop-filter: blur(12px);
}
.account-menu a { display: flex; align-items: center; gap: 9px; min-height: 44px; padding: 8px 12px; border-radius: 10px; color: var(--av-text, #505d74); font-size: 14px; }
.account-menu svg { width: 17px; height: 17px; flex: none; }
.account-menu a:hover { background: #f1f4fe; }
.account-menu .router-link-exact-active { font-weight: 650; color: #2648b7; background: #ebf0ff; }
.profile-card { padding: clamp(16px, 3.5vw, 34px); border: 1px solid var(--av-border, #e6eaf2); border-radius: var(--av-radius, 22px); background: #fff; }
.profile-card h2 { font-size: 22px; }
.profile-form { display: grid; gap: 16px; max-width: 480px; margin-top: 22px; }
.profile-field { display: grid; gap: 7px; }
.profile-field label { font-size: 14px; font-weight: 650; }
.profile-field input {
  min-width: 0;
  width: 100%;
  min-height: 46px;
  padding: 8px 12px;
  border: 1px solid #c8d1e1;
  border-radius: 10px;
  color: var(--av-ink, #111827);
  background: #fff;
  font: inherit;
}
.profile-field input::placeholder { color: #606d82; }
.profile-field input[readonly] { background: #f0f3fa; }
.profile-field input[aria-invalid='true'] { border-color: #ab344b; }
.profile-page :is(a, button, input):focus-visible { outline: 2px solid var(--av-blue, #3867ff); outline-offset: 2px; }
.profile-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; }
.profile-actions :deep(.el-button) { min-height: 44px; }
.profile-actions :deep(.el-button:not(:disabled)) { border-color: transparent; background: var(--av-cta, #3867ff); }
.reset-button { min-height: 44px; padding: 8px; border: 0; background: transparent; color: #2648b7; font: inherit; cursor: pointer; }
.reset-button:disabled { opacity: .65; cursor: not-allowed; }
.profile-feedback { margin-top: 16px; }
.profile-feedback .el-button { margin-top: 10px; min-height: 44px; }
.field-error { color: #a02d44; font-size: 13px; }
.profile-saved { color: #126346; font-size: 14px; }

@media (max-width: 640px) {
  .profile-layout { grid-template-columns: minmax(0, 1fr); gap: 12px; }
  .account-menu { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .profile-header { margin-bottom: 18px; }
  .profile-header p { font-size: 14px; }
}
</style>
