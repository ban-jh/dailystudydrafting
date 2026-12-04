<script setup lang="ts">
/** 화면 제목 줄: 위 작은 글(날짜·경로), 제목, 설명, 오른쪽 버튼 영역. */
defineProps<{ title: string; eyebrow?: string; description?: string }>()
</script>

<template>
  <div class="flex flex-wrap items-end justify-between gap-4">
    <div class="flex min-w-0 flex-col gap-1.5">
      <p v-if="eyebrow" class="text-[15px] text-muted">{{ eyebrow }}</p>
      <h1 class="text-[26px] font-bold text-ink md:text-[30px]">{{ title }}</h1>
      <p v-if="description" class="max-w-[65ch] text-[15px] leading-relaxed text-muted">{{ description }}</p>
    </div>
    <div v-if="$slots.default" class="flex flex-wrap gap-2.5"><slot /></div>
  </div>
</template>
