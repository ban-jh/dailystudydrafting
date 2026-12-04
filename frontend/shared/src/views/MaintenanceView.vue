<script setup lang="ts">
/** 점검 모드 안내(관리자 외 사용자). 공지가 있으면 함께 보여준다. */
import { useAppStore } from '../stores/app'
import BaseButton from '../components/BaseButton.vue'
import BrandMark from '../components/BrandMark.vue'

const app = useAppStore()

async function retry() {
  await app.loadStatus(true)
  if (!app.maintenance) window.location.reload()
}
</script>

<template>
  <main class="flex min-h-screen flex-col items-center justify-center gap-6 bg-canvas px-6 py-16 text-center">
    <BrandMark />
    <div class="flex max-w-md flex-col gap-3">
      <h1 class="text-2xl font-bold text-ink">서비스 점검 중입니다</h1>
      <p class="text-[15px] leading-relaxed text-muted">더 나은 학습 환경을 위해 점검하고 있어요. 점검이 끝나면 다시 이용할 수 있습니다.</p>
    </div>
    <ul v-if="app.notices.length" class="flex w-full max-w-md flex-col gap-2 text-left">
      <li v-for="n in app.notices" :key="n.noticeId" class="rounded-card border border-line bg-surface px-5 py-4">
        <p class="font-bold text-ink">{{ n.title }}</p>
        <p class="mt-1 text-sm whitespace-pre-line text-body">{{ n.body }}</p>
      </li>
    </ul>
    <BaseButton variant="secondary" @click="retry">다시 확인</BaseButton>
  </main>
</template>
