<script setup lang="ts">
/** 상태 표시 알약. 색은 의미(성공·주의·위험·기본·강조)로만 고른다. */
withDefaults(defineProps<{ tone?: 'neutral' | 'primary' | 'success' | 'warning' | 'danger' }>(), { tone: 'neutral' })

const toneClass = {
  neutral: 'bg-subtle text-muted',
  primary: 'bg-primary-soft text-primary-ink',
  success: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  danger: 'bg-danger-soft text-danger',
}
</script>

<template>
  <span class="inline-flex items-center rounded-full px-2.5 py-0.5 text-[12.5px] font-medium whitespace-nowrap" :class="toneClass[tone]">
    <slot />
  </span>
</template>
