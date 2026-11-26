<template>
  <nav class="booking-steps" :aria-label="t('预订进度')">
    <ol>
      <li v-for="(label, index) in steps" :key="label"
        :aria-current="index + 1 === current ? 'step' : undefined"
        :class="{ finished: index + 1 < current }">
        <span class="step-mark" aria-hidden="true">{{ index + 1 < current ? '✓' : index + 1 }}</span>
        <span>{{ t(label) }}</span>
      </li>
    </ol>
  </nav>
</template>

<script setup>
import { t } from '@/i18n'
defineProps({ current: { type: Number, required: true } })

const steps = ['选择航班', '乘机人', '选座', '支付', '确认']
</script>

<style scoped>
.booking-steps {
  margin-bottom: clamp(20px, 4vw, 36px);
  padding: 12px 16px;
  border: 1px solid var(--av-border, #e6eaf2);
  border-radius: var(--av-radius, 20px);
  background: #fff;
}

.booking-steps ol { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); list-style: none; }
.booking-steps li {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 42px;
  color: var(--av-text, #667085);
  font-size: 14px;
}
.booking-steps li + li::before {
  content: '';
  position: absolute;
  left: 0;
  height: 14px;
  border-left: 1px solid var(--av-border, #e6eaf2);
}
.step-mark {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: #edf1f8;
  font-size: 12px;
  font-weight: 700;
}
.finished .step-mark { background: #e6f8f2; color: #166c56; }
.booking-steps [aria-current="step"] { font-weight: 700; color: var(--av-ink, #111827); }
.booking-steps [aria-current="step"] .step-mark { background: var(--av-cta, #3867ff); color: #fff; }

@media (max-width: 540px) {
  .booking-steps { padding: 10px 4px; }
  .booking-steps li { flex-direction: column; font-size: 12px; gap: 4px; }
  .booking-steps li + li::before { height: 18px; top: 12px; }
}
</style>
