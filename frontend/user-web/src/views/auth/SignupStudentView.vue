<script setup lang="ts">
/** AU-02 학생 회원가입. 만 14세 미만은 보호자 동의 전까지 동의 대기 상태로 가입한다. */
import { computed, reactive, ref, toRef } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import FormField from '@shared/components/FormField.vue'
import SelectField from '@shared/components/SelectField.vue'
import { errorMessage, fieldErrors, focusFirstError } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { email as emailRule, maxLength, password as passwordRule, required, sameAs, validate } from '@shared/utils/validators'
import AuthShell from '@/components/AuthShell.vue'
import { useEmailCheck } from '@/composables/useEmailCheck'
import { authApi, newKey } from '@/api'

const app = useAppStore()
const form = reactive({
  name: '', email: '', password: '', passwordConfirm: '', birthDate: '', schoolName: '',
  schoolLevel: 'MIDDLE', grade: 'MIDDLE_1', termsAgreed: false,
})
const errors = reactive<Record<string, string>>({})
const loading = ref(false)
const failure = ref('')
const done = ref<{ status: string } | null>(null)
const key = newKey()
const emailCheck = useEmailCheck(toRef(form, 'email'))

const gradeOptions = computed(() => {
  const level = form.schoolLevel
  return [1, 2, 3].map((n) => ({ value: `${level}_${n}`, label: `${level === 'MIDDLE' ? '중' : '고'}${n}` }))
})

function onLevelChange() {
  form.grade = `${form.schoolLevel}_1`
}

/** 만 나이 14세 미만 여부(가입 안내용, 최종 판단은 서버) */
const under14 = computed(() => {
  if (!form.birthDate) return false
  const birth = new Date(form.birthDate)
  const now = new Date()
  let age = now.getFullYear() - birth.getFullYear()
  if (now.getMonth() < birth.getMonth() || (now.getMonth() === birth.getMonth() && now.getDate() < birth.getDate())) age--
  return age < 14
})

function check(): boolean {
  errors.name = validate(form.name, required('이름'), maxLength(50)) ?? ''
  errors.email = validate(form.email.trim(), required('이메일'), emailRule)
    ?? (emailCheck.isChecked() ? '' : '이메일 중복 확인을 해 주세요.')
  errors.password = validate(form.password, required('비밀번호'), passwordRule) ?? ''
  errors.passwordConfirm = validate(form.passwordConfirm, required('비밀번호 확인'), sameAs(() => form.password)) ?? ''
  errors.birthDate = form.birthDate ? '' : '생년월일을 입력하세요.'
  errors.schoolName = validate(form.schoolName, required('학교명'), maxLength(100)) ?? ''
  errors.termsAgreed = form.termsAgreed ? '' : '이용약관과 개인정보 수집에 동의해야 가입할 수 있습니다.'
  const ok = !Object.values(errors).some(Boolean)
  if (!ok) focusFirstError(errors, 'su')
  return ok
}

async function submit() {
  failure.value = ''
  if (!check()) return
  loading.value = true
  try {
    const result = await authApi.signupStudent({
      name: form.name.trim(), email: form.email.trim(), password: form.password, birthDate: form.birthDate,
      schoolName: form.schoolName.trim(), schoolLevel: form.schoolLevel, grade: form.grade, termsAgreed: form.termsAgreed,
    }, key)
    done.value = { status: result.status }
  } catch (e) {
    Object.assign(errors, fieldErrors(e))
    failure.value = errorMessage(e, '가입하지 못했습니다.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell title="학생 회원가입" description="가입한 뒤 학생 정보에서 수강 과목과 교과서를 등록하면 오늘의 학습을 받을 수 있어요." wide>
    <template v-if="done">
      <AlertBox :tone="done.status === 'CONSENT_PENDING' ? 'warning' : 'success'">
        <template v-if="done.status === 'CONSENT_PENDING'">
          가입했습니다. 만 14세 미만이라 <strong>보호자 동의 후</strong> 학습할 수 있어요.
          로그인한 뒤 학생 정보에서 보호자 연결 코드를 발급해 보호자에게 전달하세요.
        </template>
        <template v-else>가입했습니다. 로그인한 뒤 학생 정보에서 수강 과목과 교과서를 등록하세요.</template>
      </AlertBox>
      <RouterLink to="/login" class="inline-flex h-12 items-center justify-center rounded-button bg-primary px-6 font-bold text-white">로그인하러 가기</RouterLink>
    </template>

    <template v-else>
      <AlertBox v-if="!app.signupEnabled" tone="warning">지금은 회원가입을 받지 않습니다. 잠시 뒤 다시 시도해 주세요.</AlertBox>
      <form class="flex flex-col gap-5" novalidate @submit.prevent="submit">
        <FormField id="su-name" v-model="form.name" label="이름" required autocomplete="name" :error="errors.name" />
        <FormField id="su-email" v-model="form.email" label="이메일(로그인 아이디)" type="email" required autocomplete="email"
          :error="errors.email || (emailCheck.message.value && !emailCheck.message.value.ok ? emailCheck.message.value.text : '')"
          :hint="emailCheck.message.value?.ok ? emailCheck.message.value.text : undefined">
          <template #append>
            <BaseButton variant="secondary" :loading="emailCheck.checking.value" @click="emailCheck.check">중복 확인</BaseButton>
          </template>
        </FormField>
        <FormField id="su-password" v-model="form.password" label="비밀번호" type="password" required autocomplete="new-password"
          hint="8~64자, 영문·숫자·특수문자 중 2종 이상" :error="errors.password" />
        <FormField id="su-passwordConfirm" v-model="form.passwordConfirm" label="비밀번호 확인" type="password" required
          autocomplete="new-password" :error="errors.passwordConfirm" />
        <FormField id="su-birthDate" v-model="form.birthDate" label="생년월일" type="date" required :error="errors.birthDate"
          hint="만 14세 미만 여부 확인에만 씁니다." />
        <AlertBox v-if="under14" tone="warning">만 14세 미만은 보호자 동의가 필요합니다. 가입 후 보호자와 연결하고 동의를 받으면 학습할 수 있어요.</AlertBox>
        <FormField id="su-schoolName" v-model="form.schoolName" label="학교명" required :error="errors.schoolName" placeholder="예) 한빛중학교" />
        <div class="grid grid-cols-2 gap-3">
          <SelectField id="su-schoolLevel" v-model="form.schoolLevel" label="학교급" required
            :options="[{ value: 'MIDDLE', label: '중학교' }, { value: 'HIGH', label: '고등학교' }]" @change="onLevelChange" />
          <SelectField id="su-grade" v-model="form.grade" label="학년" required :options="gradeOptions" />
        </div>
        <label class="flex items-start gap-3 rounded-control border border-line bg-canvas px-4 py-3 text-sm leading-relaxed">
          <input id="su-termsAgreed" v-model="form.termsAgreed" type="checkbox" class="mt-1 size-4 accent-primary" />
          <span><strong class="text-ink">(필수)</strong> 이용약관과 개인정보 수집·이용(이름, 이메일, 생년월일, 학교·학년)에 동의합니다.</span>
        </label>
        <span v-if="errors.termsAgreed" class="-mt-3 text-[13px] text-danger">{{ errors.termsAgreed }}</span>
        <AlertBox v-if="failure" tone="error">{{ failure }}</AlertBox>
        <BaseButton type="submit" size="lg" block :loading="loading" :disabled="!app.signupEnabled">가입하기</BaseButton>
      </form>
    </template>
  </AuthShell>
</template>
