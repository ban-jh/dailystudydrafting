<script setup lang="ts">
/** 페이지 이동. API 응답(PageData)의 page·totalPages 를 그대로 받는다. */
import { computed } from 'vue'
import { pageWindow } from '../utils/pagination'

const page = defineModel<number>('page', { required: true })
const props = withDefaults(defineProps<{ totalPages: number; windowSize?: number }>(), { windowSize: 5 })

const pages = computed(() => pageWindow(page.value, props.totalPages, props.windowSize))

function go(p: number) {
  if (p >= 1 && p <= props.totalPages && p !== page.value) page.value = p
}

const btn = 'flex size-9 items-center justify-center rounded-control text-sm tabular-nums transition-colors disabled:cursor-not-allowed disabled:opacity-40'
</script>

<template>
  <nav v-if="totalPages > 1" aria-label="페이지 이동" class="flex items-center justify-center gap-1">
    <button type="button" :class="[btn, 'text-body hover:bg-subtle']" :disabled="page <= 1" aria-label="이전 페이지"
      @click="go(page - 1)">
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
        <path d="M15 18l-6-6 6-6" />
      </svg>
    </button>
    <button v-for="p in pages" :key="p" type="button" :aria-current="p === page ? 'page' : undefined"
      :class="[btn, p === page ? 'bg-primary font-bold text-white' : 'text-body hover:bg-subtle']" @click="go(p)">
      {{ p }}
    </button>
    <button type="button" :class="[btn, 'text-body hover:bg-subtle']" :disabled="page >= totalPages"
      aria-label="다음 페이지" @click="go(page + 1)">
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
        <path d="M9 18l6-6-6-6" />
      </svg>
    </button>
  </nav>
</template>
