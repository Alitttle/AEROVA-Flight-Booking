<template>
  <header class="nav-shell">
    <nav class="nav-content" :aria-label="t('主导航')">
      <RouterLink to="/" class="wordmark">
        <span class="brand-mark" aria-hidden="true"><el-icon><Position /></el-icon></span>
        <span>AEROVA</span>
      </RouterLink>
      <LanguageSwitch class="nav-language" />
      <button class="mobile-menu" type="button" @click="menuOpen = !menuOpen"
        :aria-expanded="menuOpen" aria-controls="aerova-menu" :aria-label="t('菜单')">
        <span class="menu-icon" aria-hidden="true"></span>
      </button>
      <div id="aerova-menu" class="links" :class="{ 'links-open': menuOpen }" @keydown.esc="menuOpen = false">
        <div class="nav-links">
          <RouterLink to="/flights">{{ t('航班') }}</RouterLink>
          <RouterLink :to="{ name: 'Home', hash: '#destinations' }" class="section-link" :class="{ 'hash-current': route.hash === '#destinations' }">{{ t('探索') }}</RouterLink>
          <RouterLink :to="{ name: 'Home', hash: '#featured' }" class="section-link" :class="{ 'hash-current': route.hash === '#featured' }">{{ t('特选航班') }}</RouterLink>
          <RouterLink v-if="!userStore.isAdmin" to="/my-orders">{{ t('我的行程') }}</RouterLink>
          <RouterLink v-else to="/admin/dashboard">{{ t('管理后台') }}</RouterLink>
        </div>
        <div class="account-links">
          <template v-if="!userStore.isLoggedIn">
            <RouterLink to="/login">{{ t('登录') }}</RouterLink>
            <RouterLink class="register-link" to="/register">{{ t('注册') }}</RouterLink>
          </template>
          <template v-else>
            <RouterLink class="profile-link" to="/profile">
              <span class="avatar" aria-hidden="true">{{ userStore.userInfo?.username?.slice(0, 1)?.toUpperCase() }}</span> 
              {{ t('个人资料') }}
            </RouterLink>
            <button type="button" @click="handleLogout">{{ t('退出') }}</button>
          </template>
        </div>
      </div>
    </nav>
  </header>
</template>

<script setup>
import { t } from '@/i18n'
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { Position } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import LanguageSwitch from './LanguageSwitch.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const menuOpen = ref(false)
watch(() => route.fullPath, () => { menuOpen.value = false })

function handleLogout() {
  userStore.logout()
  ElMessage.success(t('已退出登录'))
  router.push('/')
}
</script>

<style scoped>
.nav-shell {
  position: sticky;
  top: 12px;
  z-index: 12;
  margin: 12px auto 0;
  width: min(1216px, calc(100% - 64px));
  min-width: 0;
}
.nav-content {
  display: flex;
  min-height: 64px;
  align-items: center;
  gap: 34px;
  padding: 0 22px;
  color: var(--av-ink);
  border: 1px solid rgba(255,255,255,.9);
  border-radius: 20px;
  background: rgba(255,255,255,.88);
  box-shadow: 0 8px 28px #17226013;
  backdrop-filter: blur(20px);
}
.links { display: flex; align-items: center; flex: 1; min-width: 0; gap: 20px; }
.nav-links, .account-links { display: flex; align-items: center; gap: 18px; }
.account-links { margin-left: auto; }
.nav-content a, .nav-content button { display: inline-flex; align-items: center; min-height: 44px; white-space: nowrap; font-size: 14px; }
.nav-content button { font: inherit; color: inherit; border: 0; background: transparent; cursor: pointer; }
.nav-content :is(a, button):hover, .nav-content a:is(.hash-current, .router-link-exact-active:not(.wordmark, .section-link)) { color: #2849bf; }
.nav-content .wordmark { font-size: 19px; font-weight: 800; letter-spacing: .14em; gap: 9px; }
.brand-mark { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 11px; background: var(--av-cta); color: white; }
.brand-mark .el-icon { font-size: 19px; }
.nav-links :is(.hash-current, .router-link-exact-active:not(.section-link)) { background: var(--av-brand) no-repeat center bottom / 60% 2px; }
.nav-content .register-link { padding-inline: 16px; background: #eef1ff; border-radius: 11px; color: #2949b6; }
.profile-link { gap: 8px; }
.avatar { display: grid; place-items: center; width: 30px; height: 30px; border-radius: 50%; background: #e8ebff; color: #3f42ac; font-size: 14px; font-weight: 700; }
.nav-content .mobile-menu { display: none; }
.nav-language { order: 2; }
.menu-icon { position: relative; width: 19px; height: 14px; border-block: 2px solid currentColor; }
.menu-icon::after { content: ''; position: absolute; inset: 4px 0 auto; height: 2px; background: currentColor; }

@media (max-width: 960px) {
  .nav-shell { width: calc(100% - 40px); top: 8px; margin-top: 8px; }
  .nav-content { padding-inline: 14px; min-height: 56px; gap: 10px; }
  .nav-language { order: 0; margin-left: auto; }
  .nav-content .mobile-menu { display: grid; place-items: center; width: 44px; font-size: 21px; }
  .links { display: none; }
  .links-open {
    display: flex;
    position: absolute;
    top: calc(100% + 6px);
    inset-inline: 0;
    padding: 14px;
    gap: 8px;
    flex-direction: column;
    align-items: stretch;
    background: white;
    border-radius: 16px;
    border: 1px solid var(--av-border);
    box-shadow: var(--av-shadow);
  }
  .nav-links { display: grid; gap: 0; }
  .account-links { margin: 0; border-top: 1px solid var(--av-border); padding-top: 8px; }
  .nav-links :is(.hash-current, .router-link-exact-active:not(.section-link)) { background: none; font-weight: 700; }
}
</style>
