<script setup lang="ts">
/** 비밀번호 변경(ST-07, PA-03, 관리자 사용자 메뉴 공용). 성공하면 다른 기기 로그인은 끊긴다. */
import { reactive, ref } from 'vue'
import { useSessionStore } from '../auth/session'
import { errorMessage, focusFirstError } from '../composables/useLoader'
import { password as passwordRule, required, sameAs, validate } from '../utils/validators'
import AlertBox from './AlertBox.vue'
import BaseButton from './BaseButton.vue'
import FormField from './FormField.vue'

const emit = defineEmits<{ done: [] }>()
const session = useSessionStore()

const form = reactive({ current: '', next: '', confirm: '' })
const errors = reactive<Record<string, string>>({})
const loading = ref(false)
const message = ref<{ tone: 'success' | 'error'; text: string } | null>(null)

async function submit() {
  message.value = null
  errors.current = validate(form.current, required('현재 비밀번호')) ?? ''
  errors.next = validate(form.next, required('새 비밀번호'), passwordRule) ?? ''
  errors.confirm = validate(form.confirm, required('새 비밀번호 확인'), sameAs(() => form.next)) ?? ''
  if (errors.current || errors.next || errors.confirm) {
    focusFirstError(errors, 'pw')
    return
  }
  loading.value = true
  try {
    await session.changePassword(form.current, form.next)
    form.current = form.next = form.confirm = ''
    message.value = { tone: 'success', text: '비밀번호를 변경했습니다. 다른 기기에서는 다시 로그인해야 합니다.' }
    emit('done')
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e, '비밀번호를 변경하지 못했습니다.') }
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <form class="flex flex-col gap-4" novalidate @submit.prevent="submit">
    <FormField id="pw-current" v-model="form.current" label="현재 비밀번호" type="password" autocomplete="current-password" :error="errors.current" />
    <FormField id="pw-next" v-model="form.next" label="새 비밀번호" type="password" autocomplete="new-password"
      hint="8~64자, 영문·숫자·특수문자 중 2종 이상" :error="errors.next" />
    <FormField id="pw-confirm" v-model="form.confirm" label="새 비밀번호 확인" type="password" autocomplete="new-password" :error="errors.confirm" />
    <AlertBox v-if="message" :tone="message.tone">{{ message.text }}</AlertBox>
    <div><BaseButton type="submit" :loading="loading">비밀번호 변경</BaseButton></div>
  </form>
</template>
