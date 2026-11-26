import { watch } from 'vue'
import { locale } from '@/i18n'

export function useLocalizedValidation(formRef) {
  watch(locale, () => {
    const invalid = formRef.value?.fields.filter(field => field.validateState === 'error')
    if (invalid?.length) {
      formRef.value.validateField(invalid.map(field => field.prop)).catch(() => {})
    }
  }, { flush: 'post' })
}
