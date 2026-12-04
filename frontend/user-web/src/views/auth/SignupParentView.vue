<script setup lang="ts">
/** AU-03 학부모 회원가입. 가입 후 자녀가 준 연결 코드를 계정 설정에서 입력한다. */
import { reactive, ref, toRef } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import FormField from '@shared/components/FormField.vue'
import { errorMessage, fieldErrors, focusFirstError } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { email as emailRule, maxLength, password as passwordRule, required, sameAs, validate } from '@shared/utils/validators'
import AuthShell from '@/components/AuthShell.vue'
import { useEmailCheck } from '@/composables/useEmailCheck'
import { authApi, newKey } from '@/api'

const app = useAppStore()
const form = reactive({ name: '', email: '', password: '', passwordConfirm: '', phone: '', termsAgreed: false })
const errors = reactive<Record<string, string>>({})
const loading = ref(false)
const failure = ref('')
const done = ref(false)
const key = newKey()
const emailCheck = useEmailCheck(toRef(form, 'email'))

const PHONE = /^01[016789]-?\d{3,4}-?\d{4}$/

async function submit() {
  failure.value = ''
  errors.name = validate(form.name, required('이름'), maxLength(50)) ?? ''
  errors.email = validate(form.email.trim(), required('이메일'), emailRule)
    ?? (emailCheck.isChecked() ? '' : '이메일 중복 확인을 해 주세요.')
  errors.password = validate(form.password, required('비밀번호'), passwordRule) ?? ''
  errors.passwordConfirm = validate(form.passwordConfirm, required('비밀번호 확인'), sameAs(() => form.password)) ?? ''
  errors.phone = PHONE.test(form.phone.trim()) ? '' : '휴대전화 번호를 입력하세요. 예) 010-1234-5678'
  errors.termsAgreed = form.termsAgreed ? '' : '이용약관과 개인정보 수집에 동의해야 가입할 수 있습니다.'
  if (Object.values(errors).some(Boolean)) {
    focusFirstError(errors, 'sp')
    return
  }
  loading.value = true
  try {
    await authApi.signupParent({
      name: form.name.trim(), email: form.email.trim(), password: form.password, phone: form.phone.trim(),
      termsAgreed: form.termsAgreed,
    }, key)
    done.value = true
  } catch (e) {
    Object.assign(errors, fieldErrors(e))
    failure.value = errorMessage(e, '가입하지 못했습니다.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell title="학부모 회원가입" description="자녀가 학생 정보에서 발급한 연결 코드로 자녀와 연결하면 학습 결과를 볼 수 있어요." wide>
    <template v-if="done">
      <AlertBox tone="success">가입했습니다. 로그인한 뒤 <strong>자녀 연결·설정</strong>에서 자녀에게 받은 연결 코드를 입력하세요.</AlertBox>
      <RouterLink to="/login" class="inline-flex h-12 items-center justify-center rounded-button bg-primary px-6 font-bold text-white">로그인하러 가기</RouterLink>
    </template>
    <template v-else>
      <AlertBox v-if="!app.signupEnabled" tone="warning">지금은 회원가입을 받지 않습니다. 잠시 뒤 다시 시도해 주세요.</AlertBox>
      <form class="flex flex-col gap-5" novalidate @submit.prevent="submit">
        <FormField id="sp-name" v-model="form.name" label="이름" required autocomplete="name" :error="errors.name" />
        <FormField id="sp-email" v-model="form.email" label="이메일(로그인 아이디)" type="email" required autocomplete="email"
          :error="errors.email || (emailCheck.message.value && !emailCheck.message.value.ok ? emailCheck.message.value.text : '')"
          :hint="emailCheck.message.value?.ok ? emailCheck.message.value.text : undefined">
          <template #append>
            <BaseButton variant="secondary" :loading="emailCheck.checking.value" @click="emailCheck.check">중복 확인</BaseButton>
          </template>
        </FormField>
        <FormField id="sp-password" v-model="form.password" label="비밀번호" type="password" required autocomplete="new-password"
          hint="8~64자, 영문·숫자·특수문자 중 2종 이상" :error="errors.password" />
        <FormField id="sp-passwordConfirm" v-model="form.passwordConfirm" label="비밀번호 확인" type="password" required
          autocomplete="new-password" :error="errors.passwordConfirm" />
        <FormField id="sp-phone" v-model="form.phone" label="연락처" type="tel" required inputmode="tel" autocomplete="tel"
          placeholder="010-1234-5678" :error="errors.phone" />
        <label class="flex items-start gap-3 rounded-control border border-line bg-canvas px-4 py-3 text-sm leading-relaxed">
          <input id="sp-termsAgreed" v-model="form.termsAgreed" type="checkbox" class="mt-1 size-4 accent-primary" />
          <span><strong class="text-ink">(필수)</strong> 이용약관과 개인정보 수집·이용(이름, 이메일, 연락처)에 동의합니다.</span>
        </label>
        <span v-if="errors.termsAgreed" class="-mt-3 text-[13px] text-danger">{{ errors.termsAgreed }}</span>
        <AlertBox v-if="failure" tone="error">{{ failure }}</AlertBox>
        <BaseButton type="submit" size="lg" block :loading="loading" :disabled="!app.signupEnabled">가입하기</BaseButton>
      </form>
    </template>
  </AuthShell>
</template>
