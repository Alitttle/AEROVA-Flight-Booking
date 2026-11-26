<template>
  <button type="button" class="language-switch" :lang="target"
    :aria-label="target === 'en' ? 'Switch to English' : '切换到简体中文'" @click="setLocale(target)">
    <Switch aria-hidden="true" />
    {{ target === 'en' ? 'English' : '中文' }}
  </button>
</template>

<script setup>
import { computed } from 'vue'
import { Switch } from '@element-plus/icons-vue'
import { locale, setLocale } from '@/i18n'

const target = computed(() => locale.value === 'en' ? 'zh-CN' : 'en')
</script>

<style scoped>
.language-switch {
  display: inline-flex; align-items: center; justify-content: center; gap: 5px; flex: none;
  min-height: 44px; padding: 0 8px; border: 0; border-radius: 8px;
  color: inherit; background: transparent; font: inherit; font-size: 14px; cursor: pointer;
}
.language-switch:hover { background: rgba(100, 120, 165, .12); }
.language-switch svg { width: 16px; height: 16px; }
</style>
