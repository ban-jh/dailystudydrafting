<script setup lang="ts">
/** 게시 중인 공지 배너(로그인 후 상단). 닫으면 이 탭에서는 다시 보이지 않는다. */
import { computed } from 'vue'
import { useAppStore } from '../stores/app'

const app = useAppStore()
const visible = computed(() => app.notices.filter((n) => !app.dismissedNotices.includes(n.noticeId)))
</script>

<template>
  <div v-if="visible.length" class="border-b border-line bg-warning-soft">
    <div v-for="n in visible" :key="n.noticeId" class="mx-auto flex max-w-[1280px] items-start gap-3 px-4 py-2.5 text-sm md:px-8" role="status">
      <span class="shrink-0 font-bold text-warning">공지</span>
      <p class="min-w-0 flex-1 text-ink"><strong class="mr-2">{{ n.title }}</strong><span class="text-body">{{ n.body }}</span></p>
      <button type="button" class="shrink-0 text-muted hover:text-ink" :aria-label="`공지 닫기: ${n.title}`" @click="app.dismissNotice(n.noticeId)">닫기</button>
    </div>
  </div>
</template>
