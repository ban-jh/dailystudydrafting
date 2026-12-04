<script setup lang="ts">
/** 빈 목록·오류·권한 없음 등 상태 안내 (11_화면컨텐츠 공통 상태 처리) */
defineProps<{ title: string; description?: string }>()
</script>

<template>
  <div class="flex flex-col items-center gap-3 rounded-card border border-line bg-surface px-6 py-14 text-center">
    <p class="text-lg font-bold text-ink">{{ title }}</p>
    <p v-if="description" class="max-w-md text-[15px] leading-relaxed text-muted">{{ description }}</p>
    <div class="mt-2 flex gap-2.5"><slot /></div>
  </div>
</template>
