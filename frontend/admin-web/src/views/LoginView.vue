<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError } from '@shared/api/http'
import { useSessionStore } from '@shared/auth/session'
import BaseButton from '@shared/components/BaseButton.vue'
import BrandMark from '@shared/components/BrandMark.vue'
import FormField from '@shared/components/FormField.vue'
import { ADMIN_HOME } from '@/navigation'

/** AD-00 관리자 로그인. 가입·찾기 링크 없음. */
const session = useSessionStore()
const router = useRouter()
const route = useRoute()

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
    router.replace(redirect ?? ADMIN_HOME)
  } catch (e) {
    errorMessage.value = e instanceof ApiError ? e.message : '로그인하지 못했습니다.'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="flex min-h-screen items-center justify-center bg-[#eef1f6] px-6 py-12">
    <div class="flex w-full max-w-[420px] flex-col gap-5">
      <div class="flex justify-center"><BrandMark admin /></div>
      <form class="flex flex-col gap-5 rounded-card border border-line bg-surface p-9 shadow-card" novalidate @submit.prevent="submit">
        <div class="flex flex-col gap-1.5">
          <h1 class="text-2xl font-bold">관리자 로그인</h1>
          <p class="text-sm text-muted">관리자 역할 계정만 로그인할 수 있습니다.</p>
        </div>
        <FormField id="admin-email" v-model="email" label="이메일" type="email" autocomplete="username" />
        <FormField id="admin-password" v-model="password" label="비밀번호" type="password" autocomplete="current-password" />
        <p v-if="errorMessage" role="alert" class="rounded-control bg-danger-soft px-3.5 py-3 text-sm text-danger">{{ errorMessage }}</p>
        <BaseButton type="submit" variant="dark" size="lg" block :loading="loading">로그인</BaseButton>
      </form>
      <p class="text-center text-[13px] leading-relaxed text-muted">
        비밀번호를 잊었다면 다른 관리자에게 초기화를 요청하세요.<br />모든 관리자 작업은 감사 로그에 기록됩니다.
      </p>
    </div>
  </main>
</template>
