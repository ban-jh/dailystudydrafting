<script setup lang="ts">
import { computed } from 'vue'
import StateMessage from '@shared/components/StateMessage.vue'

/**
 * ST-01 오늘의 학습 — 화면 틀(A안).
 * 개발 6단계에서 GET /api/user/student/today 결과로 items 와 state 를 채운다.
 * state: READY | CONSENT_PENDING | NO_COURSE | NO_SCHEDULE (12_개발기준 4장)
 */
const today = computed(() =>
  new Intl.DateTimeFormat('ko-KR', { dateStyle: 'full', timeZone: 'Asia/Seoul' }).format(new Date()),
)
</script>

<template>
  <div class="flex flex-col gap-6">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div class="flex flex-col gap-1.5">
        <p class="text-[15px] text-muted">{{ today }}</p>
        <h1 class="text-[32px] font-bold">오늘의 학습</h1>
      </div>
      <div class="flex flex-wrap gap-2.5">
        <RouterLink to="/student/courses"
          class="inline-flex h-12 items-center rounded-button border border-line-strong bg-surface px-[18px] text-[15px]">과목 직접 선택</RouterLink>
      </div>
    </div>

    <StateMessage title="오늘 편성된 학습이 없습니다" description="학습 API가 연결되면 오늘 배정된 과목·챕터가 여기에 표시됩니다.">
      <RouterLink to="/student/courses"
        class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">과목 선택하기</RouterLink>
    </StateMessage>
  </div>
</template>
