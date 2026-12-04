<script setup lang="ts">
/** 화면 안 안내·오류·완료 문구. 오류는 스크린리더가 바로 읽도록 role=alert. */
withDefaults(defineProps<{ tone?: 'info' | 'success' | 'warning' | 'error' }>(), { tone: 'info' })

const toneClass = {
  info: 'bg-primary-soft text-primary-ink',
  success: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  error: 'bg-danger-soft text-danger',
}
</script>

<template>
  <div :role="tone === 'error' ? 'alert' : 'status'" class="flex flex-wrap items-center gap-x-3 gap-y-2 rounded-control px-4 py-3 text-sm leading-relaxed" :class="toneClass[tone]">
    <div class="min-w-0 flex-1"><slot /></div>
    <slot name="actions" />
  </div>
</template>
