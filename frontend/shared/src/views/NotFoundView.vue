<script setup lang="ts">
import StateMessage from '../components/StateMessage.vue'

defineProps<{ homePath: string }>()
</script>

<template>
  <main class="mx-auto max-w-[720px] px-6 py-20">
    <StateMessage title="페이지를 찾을 수 없습니다" description="주소가 바뀌었거나 없는 화면입니다.">
      <RouterLink :to="homePath"
        class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">첫 화면으로</RouterLink>
    </StateMessage>
  </main>
</template>
