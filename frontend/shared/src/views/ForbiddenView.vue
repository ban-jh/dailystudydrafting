<script setup lang="ts">
import StateMessage from '../components/StateMessage.vue'

defineProps<{ homePath: string }>()
</script>

<template>
  <main class="mx-auto max-w-[720px] px-6 py-20">
    <StateMessage title="접근 권한이 없습니다" description="이 화면을 볼 수 있는 권한이 없습니다. 첫 화면으로 이동해 주세요.">
      <RouterLink :to="homePath"
        class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">첫 화면으로</RouterLink>
    </StateMessage>
  </main>
</template>
