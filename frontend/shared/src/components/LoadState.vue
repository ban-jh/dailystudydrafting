<script setup lang="ts">
/**
 * 불러오기 상태 한 곳 처리: 로딩 → 스켈레톤, 오류 → 다시 시도, 그 밖에는 내용.
 * useLoader 의 loading·error 를 그대로 넘긴다.
 */
import BaseButton from './BaseButton.vue'
import StateMessage from './StateMessage.vue'

defineProps<{ loading: boolean; error: string | null; ready?: boolean; rows?: number }>()
const emit = defineEmits<{ retry: [] }>()
</script>

<template>
  <div v-if="loading && !ready" class="flex flex-col gap-3" aria-busy="true" aria-label="불러오는 중">
    <div v-for="i in rows ?? 3" :key="i" class="h-16 animate-pulse rounded-card bg-surface ring-1 ring-line" />
  </div>
  <StateMessage v-else-if="error" title="불러오지 못했습니다" :description="error">
    <BaseButton variant="secondary" @click="emit('retry')">다시 시도</BaseButton>
  </StateMessage>
  <slot v-else />
</template>
