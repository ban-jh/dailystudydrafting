import { ref, watch, type Ref } from 'vue'
import { errorMessage } from '@shared/composables/useLoader'
import { email as emailRule, validate } from '@shared/utils/validators'
import { authApi } from '@/api'

/** 가입 화면 이메일 중복 확인. 이메일을 바꾸면 확인 결과를 지운다. */
export function useEmailCheck(email: Ref<string>) {
  const checkedEmail = ref<string | null>(null)
  const checking = ref(false)
  const message = ref<{ ok: boolean; text: string } | null>(null)

  watch(email, () => {
    checkedEmail.value = null
    message.value = null
  })

  async function check() {
    const invalid = validate(email.value.trim(), emailRule)
    if (invalid) {
      message.value = { ok: false, text: invalid }
      return
    }
    checking.value = true
    try {
      const res = await authApi.checkEmail(email.value.trim())
      checkedEmail.value = res.available ? email.value.trim() : null
      message.value = res.available
        ? { ok: true, text: '사용할 수 있는 이메일입니다.' }
        : { ok: false, text: '이미 가입된 이메일입니다.' }
    } catch (e) {
      message.value = { ok: false, text: errorMessage(e, '확인하지 못했습니다.') }
    } finally {
      checking.value = false
    }
  }

  const isChecked = () => checkedEmail.value !== null && checkedEmail.value === email.value.trim()
  return { check, checking, message, isChecked }
}
