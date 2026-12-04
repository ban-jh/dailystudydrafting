<script setup lang="ts">
/** AU-05 비밀번호 찾기: 이메일 → 인증번호(6자리, 5분) 확인 → 새 비밀번호 → 로그인 화면 */
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import FormField from '@shared/components/FormField.vue'
import { errorMessage } from '@shared/composables/useLoader'
import { email as emailRule, password as passwordRule, required, sameAs, validate, verificationCode } from '@shared/utils/validators'
import AuthShell from '@/components/AuthShell.vue'
import { authApi } from '@/api'

const router = useRouter()
const step = ref<'email' | 'code' | 'password' | 'done'>('email')
const email = ref('')
const code = ref('')
const token = ref('')
const password = ref('')
const passwordConfirm = ref('')
const error = ref('')
const info = ref('')
const loading = ref(false)

async function run(action: () => Promise<void>) {
  error.value = ''
  loading.value = true
  try {
    await action()
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    loading.value = false
  }
}

function send() {
  const invalid = validate(email.value.trim(), required('이메일'), emailRule)
  if (invalid) {
    error.value = invalid
    return
  }
  run(async () => {
    await authApi.sendCode(email.value.trim())
    info.value = '가입된 이메일이면 인증번호를 보냈습니다. 5분 안에 입력하세요.'
    step.value = 'code'
  })
}

function confirm() {
  const invalid = validate(code.value.trim(), verificationCode)
  if (invalid) {
    error.value = invalid
    return
  }
  run(async () => {
    token.value = (await authApi.confirmCode(email.value.trim(), code.value.trim())).verificationToken
    info.value = ''
    step.value = 'password'
  })
}

function reset() {
  const invalid = validate(password.value, required('새 비밀번호'), passwordRule)
    ?? validate(passwordConfirm.value, sameAs(() => password.value))
  if (invalid) {
    error.value = invalid
    return
  }
  run(async () => {
    await authApi.resetPassword(token.value, password.value)
    step.value = 'done'
  })
}
</script>

<template>
  <AuthShell title="비밀번호 찾기" description="가입한 이메일로 인증번호를 받아 새 비밀번호를 설정합니다.">
    <ol class="flex gap-2 text-[13px]" aria-label="진행 단계">
      <li v-for="(s, i) in ['이메일 확인', '인증번호', '새 비밀번호']" :key="s"
        class="flex-1 rounded-full px-3 py-1.5 text-center"
        :class="['email', 'code', 'password', 'done'].indexOf(step) >= i ? 'bg-primary-soft font-bold text-primary' : 'bg-subtle text-muted'">
        {{ i + 1 }}. {{ s }}
      </li>
    </ol>

    <form v-if="step === 'email'" class="flex flex-col gap-5" novalidate @submit.prevent="send">
      <FormField id="fp-email" v-model="email" label="이메일" type="email" required autocomplete="email" />
      <AlertBox v-if="error" tone="error">{{ error }}</AlertBox>
      <BaseButton type="submit" size="lg" block :loading="loading">인증번호 받기</BaseButton>
    </form>

    <form v-else-if="step === 'code'" class="flex flex-col gap-5" novalidate @submit.prevent="confirm">
      <AlertBox v-if="info">{{ info }}</AlertBox>
      <FormField id="fp-code" v-model="code" label="인증번호 6자리" inputmode="numeric" :maxlength="6" autocomplete="one-time-code" required />
      <AlertBox v-if="error" tone="error">{{ error }}</AlertBox>
      <BaseButton type="submit" size="lg" block :loading="loading">확인</BaseButton>
      <button type="button" class="text-sm text-primary" :disabled="loading" @click="send">인증번호 다시 받기</button>
    </form>

    <form v-else-if="step === 'password'" class="flex flex-col gap-5" novalidate @submit.prevent="reset">
      <FormField id="fp-password" v-model="password" label="새 비밀번호" type="password" autocomplete="new-password" required
        hint="8~64자, 영문·숫자·특수문자 중 2종 이상" />
      <FormField id="fp-passwordConfirm" v-model="passwordConfirm" label="새 비밀번호 확인" type="password" autocomplete="new-password" required />
      <AlertBox v-if="error" tone="error">{{ error }}</AlertBox>
      <BaseButton type="submit" size="lg" block :loading="loading">비밀번호 변경</BaseButton>
    </form>

    <template v-else>
      <AlertBox tone="success">비밀번호를 바꿨습니다. 새 비밀번호로 로그인하세요.</AlertBox>
      <BaseButton size="lg" block @click="router.push('/login')">로그인 화면으로</BaseButton>
    </template>
  </AuthShell>
</template>
