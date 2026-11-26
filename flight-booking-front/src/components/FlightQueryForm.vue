<template>
  <el-form
    ref="formRef"
    :model="model"
    :rules="rules"
    :validate-on-rule-change="false"
    label-position="top"
    class="query-form"
    :class="{ 'query-form--number': mode === 'flightNo' }"
    @submit.prevent="submit"
  >
    <template v-if="mode === 'city'">
      <el-form-item :label="t('出发城市')" prop="departure">
        <el-select v-model="model.departure" :placeholder="t('选择出发城市')" filterable>
          <el-option v-for="city in cities" :key="city" :label="place(city)" :value="city" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('到达城市')" prop="destination">
        <el-select v-model="model.destination" :placeholder="t('选择到达城市')" filterable>
          <el-option v-for="city in cities" :key="city" :label="place(city)" :value="city" />
        </el-select>
      </el-form-item>
    </template>
    <el-form-item v-else :label="t('航班号')" prop="flightNo">
      <el-input v-model="model.flightNo" :placeholder="t('例如 CA1234')" />
    </el-form-item>
    <el-form-item :label="t('出发日期')" prop="date" class="date-field">
      <el-date-picker ref="datePicker" v-model="model.date" type="date" :placeholder="t('选择日期')"
        value-format="YYYY-MM-DD" :disabled-date="disabledDate" />
    </el-form-item>
    <slot name="fields" />
    <div class="query-actions">
      <el-button class="query-submit" type="primary" native-type="submit" :loading="loading" :icon="Search">
        {{ t(submitLabel) }}
      </el-button>
      <slot name="actions" />
    </div>
  </el-form>
</template>

<script setup>
import { useLocalizedValidation } from '@/utils/localizedValidation'
import { computed, ref } from 'vue'
import { t, place } from '@/i18n'
import { Search } from '@element-plus/icons-vue'

const model = defineModel({ type: Object, required: true })
const props = defineProps({
  mode: { type: String, default: 'city' },
  loading: Boolean,
  submitLabel: { type: String, default: '查询' }
})
const emit = defineEmits(['search'])
const formRef = ref()
const datePicker = ref()
import { flightCities as cities } from '@/utils/flightCities'

const rules = computed(() => ({
  date: [{ required: true, message: t('请选择日期'), trigger: 'change' }],
  ...(props.mode === 'city' ? {
    departure: [{ required: true, message: t('请选择出发城市'), trigger: 'change' }],
    destination: [
      { required: true, message: t('请选择到达城市'), trigger: 'change' },
      {
        validator: (_, value, callback) => {
          callback(value && value === model.value.departure ? new Error(t('到达城市不能与出发城市相同')) : undefined)
        },
        trigger: 'change'
      }
    ]
  } : {
    flightNo: [{ required: true, whitespace: true, message: t('请输入航班号'), trigger: 'blur' }]
  })
}))


function disabledDate(date) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date < today
}

async function submit() {
  if (props.loading || !await formRef.value.validate().catch(() => false)) return
  const { departure, destination, date, flightNo } = model.value
  emit('search', props.mode === 'city' ? { departure, destination, date } : { flightNo: flightNo.trim(), date })
}

defineExpose({
  submit,
  focusDate: () => datePicker.value?.focus(),
  clearValidation: () => formRef.value?.clearValidate()
})
</script>

<style scoped>
.query-form {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr)) auto;
  align-items: start;
  gap: 16px;
}

.query-form--number { grid-template-columns: repeat(2, minmax(0, 1fr)) auto; }
.query-form :deep(.el-form-item) { min-width: 0; margin-bottom: 4px; }
.query-form :deep(.el-form-item__label) { color: #343d4b; }
.query-form :deep(.el-select), .query-form :deep(.el-date-editor) { width: 100%; }
.query-form :deep(.el-select__wrapper), .query-form :deep(.el-input__wrapper) { min-height: 44px; }
.query-actions { display: flex; align-items: center; gap: 8px; padding-top: 30px; }
.query-actions :deep(.el-button) { min-height: 44px; margin: 0; }
.query-submit { background: var(--av-cta); border-color: transparent; font-weight: 650; }
.query-submit:hover { filter: brightness(1.08); }

@media (max-width: 720px) {
  .query-form, .query-form--number { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
  .query-form--number .query-actions { padding-top: 0; }
  .query-actions { flex-wrap: wrap; }
}

@media (max-width: 460px) {
  .query-actions { grid-column: 1 / -1; padding-top: 0; }
  .query-submit { flex: 1; }
  .date-field { grid-column: 1 / -1; }
  .query-form--number { grid-template-columns: 1fr; }
  .query-form :deep(.el-form-item) { margin-bottom: 10px; }
}
</style>
