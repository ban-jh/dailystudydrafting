<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError } from '@shared/api/http'
import { useSessionStore } from '@shared/auth/session'
import BaseButton from '@shared/components/BaseButton.vue'
import BrandMark from '@shared/components/BrandMark.vue'
import FormField from '@shared/components/FormField.vue'
import { HOME_BY_ROLE } from '@/navigation'

/** AU-01 로그인. 역할 탭은 가입 안내용이고 실제 역할은 계정 정보로 판정한다. */
const session = useSessionStore()
const router = useRouter()
const route = useRoute()

const tab = ref<'STUDENT' | 'PARENT'>('STUDENT')
const email = ref('')
const password = ref('')
const loading = ref(false)
const errorMessage = ref('')

async function submit() {
  errorMessage.value = ''
  loading.value = true
  try {
    await session.login(email.value, password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : null
    router.replace(redirect ?? HOME_BY_ROLE[session.role ?? 'STUDENT'])
  } catch (e) {
    errorMessage.value = e instanceof ApiError ? e.message : '로그인하지 못했습니다.'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="flex min-h-screen flex-col bg-canvas">
    <header class="flex h-16 items-center border-b border-line bg-surface px-4 md:px-8">
      <BrandMark />
    </header>
    <main class="flex flex-1 items-center justify-center px-4 py-10 md:px-6 md:py-12">
      <div class="flex w-full max-w-[1040px] flex-wrap overflow-hidden rounded-[20px] border border-line bg-surface">
        <section class="flex flex-[1_1_380px] flex-col justify-between gap-8 bg-primary-soft p-8 md:p-12">
          <div class="flex flex-col gap-3.5">
            <p class="text-sm font-bold text-primary">매일 한 챕터씩</p>
            <h1 class="text-[28px] leading-snug font-bold md:text-[32px]">오늘 배울 내용이<br />이미 준비되어 있어요</h1>
            <p class="text-base leading-relaxed text-body">내 교과서에 맞춘 핵심 개념과 문제를 매일 받아보세요. 학부모님은 자녀가 푼 결과를 확인할 수 있어요.</p>
          </div>
        </section>

        <section class="flex flex-[1_1_400px] flex-col gap-6 p-8 md:p-12">
          <div class="flex flex-col gap-1.5">
            <h2 class="text-[26px] font-bold">로그인</h2>
            <p class="text-[15px] text-muted">학생·학부모 모두 이메일로 로그인합니다.</p>
          </div>

          <div class="flex gap-1 rounded-button bg-subtle p-1" role="tablist" aria-label="사용자 유형">
            <button v-for="t in (['STUDENT', 'PARENT'] as const)" :key="t" type="button" role="tab"
              :aria-selected="tab === t" @click="tab = t"
              class="h-11 flex-1 rounded-[9px] text-[15px]"
              :class="tab === t ? 'bg-surface font-bold text-ink shadow-card' : 'text-muted'">
              {{ t === 'STUDENT' ? '학생' : '학부모' }}
            </button>
          </div>

          <form class="flex flex-col gap-5" novalidate @submit.prevent="submit">
            <FormField id="login-email" v-model="email" label="이메일" type="email" autocomplete="email" />
            <FormField id="login-password" v-model="password" label="비밀번호" type="password" autocomplete="current-password" />
            <p v-if="errorMessage" role="alert" class="rounded-control bg-danger-soft px-3.5 py-3 text-sm text-danger">{{ errorMessage }}</p>
            <BaseButton type="submit" size="lg" block :loading="loading">로그인</BaseButton>
          </form>

          <div class="flex flex-wrap justify-between gap-3 text-sm">
            <RouterLink to="/find-password" class="text-primary">비밀번호 찾기</RouterLink>
            <RouterLink :to="tab === 'STUDENT' ? '/signup/student' : '/signup/parent'" class="text-primary">
              {{ tab === 'STUDENT' ? '학생' : '학부모' }} 회원가입
            </RouterLink>
          </div>
          <p class="rounded-control bg-canvas px-3.5 py-3 text-[13px] leading-relaxed text-muted">5회 연속 틀리면 10분 동안 로그인이 제한됩니다.</p>
        </section>
      </div>
    </main>
  </div>
</template>
